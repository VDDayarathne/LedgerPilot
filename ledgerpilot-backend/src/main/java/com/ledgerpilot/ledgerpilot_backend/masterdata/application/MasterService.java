package com.ledgerpilot.ledgerpilot_backend.masterdata.application;

import com.ledgerpilot.ledgerpilot_backend.masterdata.domain.*;
import com.ledgerpilot.ledgerpilot_backend.masterdata.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.masterdata.api.MasterContracts.*;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.TenantService;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.common.api.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.*;

@Service @Transactional(readOnly=true)
public class MasterService {
    private final MasterRepository records;
    private final MasterHistoryRepository history;
    private final TenantAccessService access;
    private final TenantService tenants;
    private final AuditService audit;
    private final ObjectMapper json;
    public MasterService(MasterRepository r,MasterHistoryRepository h,TenantAccessService a,TenantService t,AuditService au,ObjectMapper j){records=r;history=h;access=a;tenants=t;audit=au;json=j;}

    public Catalog catalog(){var c=access.context(Permission.MASTER_READ);return new Catalog(List.of(MasterKind.values()),c.permissions().contains(Permission.MASTER_MANAGE),List.of(defaultType("INVOICE","Invoice"),defaultType("RECEIPT","Receipt")));}
    private View defaultType(String code,String name){return new View("system:"+code,MasterKind.DOCUMENT_TYPE,code,name,"System document label; tenant overrides do not alter scan/media safety rules.",null,null,null,null,true,0,null,"SYSTEM");}
    public Page<View> list(MasterKind kind,String q,String state,int page,int size,String sort){
        var c=access.context(Permission.MASTER_READ);if(q.length()>160)throw error(422,"INVALID_SEARCH","Use at most 160 search characters.");
        if(!Set.of("","active","inactive").contains(state))throw error(422,"INVALID_STATUS","Select active or inactive status.");
        var paging=ListSort.apply(page(page,size),sort,"code,asc",Map.of("code","code","name","name","updatedAt","updatedAt","active","active"));
        String needle="%"+q.trim().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";
        return records.findAll((root,query,cb)->{
            var clauses=new ArrayList<jakarta.persistence.criteria.Predicate>();clauses.add(cb.equal(root.get("tenantId"),c.tenantId()));clauses.add(cb.equal(root.get("kind"),kind));
            if(!q.isBlank())clauses.add(cb.or(cb.like(cb.lower(root.get("code")),needle,'\\'),cb.like(cb.lower(root.get("name")),needle,'\\')));
            if(!state.isBlank())clauses.add(cb.equal(root.get("active"),state.equals("active")));
            return cb.and(clauses.toArray(jakarta.persistence.criteria.Predicate[]::new));
        },paging).map(this::view);
    }
    public View detail(String id){var c=access.context(Permission.MASTER_READ);return view(find(c.tenantId(),id));}
    public Page<History> history(String id,int page,int size){var c=access.context(Permission.MASTER_READ);find(c.tenantId(),id);return history.findByTenantIdAndRecordIdOrderByCreatedAtDescIdDesc(c.tenantId(),id,page(page,size)).map(h->new History(h.getId(),h.getActorId(),h.getAction(),h.getCreatedAt(),json.readValue(h.getSnapshot(),View.class)));}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View create(Create input){return create(tenants.lockForOperation(Permission.MASTER_MANAGE),input);}
    private View create(TenantAccessService.Context c,Create input){
        if(records.existsByTenantIdAndKindAndCode(c.tenantId(),input.kind(),input.code()))throw error(409,"MASTER_CODE_EXISTS","This code already exists in this catalog, including inactive records.");
        if(records.countByTenantIdAndKind(c.tenantId(),input.kind())>=10000)throw error(422,"MASTER_LIMIT","This catalog has reached 10,000 records.");
        var record=new MasterRecord();record.setTenantId(c.tenantId());record.setKind(input.kind());record.setCode(input.code());
        apply(c,record,new Update(input.name(),input.description(),input.branchId(),input.paymentDays(),input.validFrom(),input.validUntil(),true,0));
        records.saveAndFlush(record);saveHistory(c,record,"CREATED");return view(record);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public List<View> importRecords(Import input){var c=tenants.lockForOperation(Permission.MASTER_MANAGE);var result=new ArrayList<View>();for(var row:input.records())result.add(create(c,row));return result;}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View update(String id,Update input){
        var c=tenants.lockForOperation(Permission.MASTER_MANAGE);var record=find(c.tenantId(),id);
        if(record.getVersion()!=input.version())throw error(409,"MASTER_VERSION_CONFLICT","This record changed. Reload before saving.");
        if(!input.active()&&record.getKind()==MasterKind.BRANCH&&records.existsByTenantIdAndBranchIdAndActiveTrue(c.tenantId(),id))throw error(409,"MASTER_IN_USE","Deactivate or reassign active child records first.");
        apply(c,record,input);records.flush();saveHistory(c,record,"UPDATED");return view(record);
    }
    private void apply(TenantAccessService.Context c,MasterRecord record,Update input){
        if(input.validFrom()!=null&&input.validUntil()!=null&&input.validUntil().isBefore(input.validFrom()))throw error(422,"INVALID_EFFECTIVE_DATES","Effective end must be on or after start.");
        String branch=input.branchId()==null||input.branchId().isBlank()?null:input.branchId();
        if(branch!=null){
            if(!Set.of(MasterKind.COST_CENTER,MasterKind.PROJECT).contains(record.getKind()))throw error(422,"INVALID_MASTER_RELATIONSHIP","Only projects and cost centers can reference branches.");
            var parent=find(c.tenantId(),branch);if(parent.getKind()!=MasterKind.BRANCH||input.active()&&!parent.isActive())throw error(422,"INVALID_MASTER_BRANCH","Choose a branch in this organization; active children require an active branch.");
            if(input.active()&&((parent.getValidFrom()!=null&&(input.validFrom()==null||input.validFrom().isBefore(parent.getValidFrom())))||(parent.getValidUntil()!=null&&(input.validUntil()==null||input.validUntil().isAfter(parent.getValidUntil())))))throw error(422,"INVALID_MASTER_DATES","Child effective dates must fit within the branch dates.");
        }
        if((record.getKind()==MasterKind.PAYMENT_TERM)!=(input.paymentDays()!=null))throw error(422,"INVALID_PAYMENT_DAYS","Payment terms require days; other catalog kinds must omit them.");
        if(record.getKind()==MasterKind.BRANCH&&record.getId()!=null&&records.existsByTenantIdAndBranchIdAndActiveTrue(c.tenantId(),record.getId())&&(!Objects.equals(record.getValidFrom(),input.validFrom())||!Objects.equals(record.getValidUntil(),input.validUntil())))throw error(409,"MASTER_IN_USE","Reassign active children before changing branch effective dates.");
        record.setName(input.name().trim());record.setDescription(input.description().trim());record.setBranchId(branch);record.setPaymentDays(input.paymentDays());record.setValidFrom(input.validFrom());record.setValidUntil(input.validUntil());record.setActive(input.active());
    }
    private void saveHistory(TenantAccessService.Context c,MasterRecord record,String action){var h=new MasterHistory();h.setTenantId(c.tenantId());h.setRecordId(record.getId());h.setActorId(c.actorId());h.setAction(action);h.setSnapshot(json.writeValueAsString(view(record)));history.save(h);audit.record(c.tenantId(),c.actorId(),"MASTER_"+action,"MASTER_RECORD",record.getId(),"kind="+record.getKind()+";code="+record.getCode()+";version="+record.getVersion());}
    private MasterRecord find(String tenant,String id){return records.findByTenantIdAndId(tenant,id).orElseThrow(()->error(404,"MASTER_NOT_FOUND","Master record not found."));}
    private View view(MasterRecord r){return new View(r.getId(),r.getKind(),r.getCode(),r.getName(),r.getDescription(),r.getBranchId(),r.getPaymentDays(),r.getValidFrom(),r.getValidUntil(),r.isActive(),r.getVersion(),r.getUpdatedAt(),"ORGANIZATION");}
    private PageRequest page(int page,int size){if(page<0||size<1||size>100)throw error(422,"INVALID_PAGE","Page must be nonnegative and size between 1 and 100.");return PageRequest.of(page,size);}
    private ApiException error(int status,String code,String text){return new ApiException(HttpStatus.valueOf(status),code,text);}
}
