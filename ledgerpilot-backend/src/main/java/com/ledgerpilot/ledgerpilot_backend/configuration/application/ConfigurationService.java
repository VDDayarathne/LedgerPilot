package com.ledgerpilot.ledgerpilot_backend.configuration.application;

import com.ledgerpilot.ledgerpilot_backend.configuration.api.ConfigurationContracts.*;
import com.ledgerpilot.ledgerpilot_backend.configuration.domain.ConfigurationRevision;
import com.ledgerpilot.ledgerpilot_backend.configuration.persistence.ConfigurationRepository;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.TenantService;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;

/** Registered, typed presentation settings only. Financial/security invariants are not configurable keys. */
@Service @Transactional(readOnly=true)
public class ConfigurationService {
    private static final Map<String,Definition> DEFINITIONS=Map.of(
        "MASTER_PAGE_SIZE",new Definition("MASTER_PAGE_SIZE","Master-data page size","Rows per page in the master-data workspace. Personal preferences take precedence over organization defaults.","15",List.of("10","15","25","50","100"),List.of("ORGANIZATION","USER")));
    private final ConfigurationRepository repository;
    private final TenantAccessService access;
    private final TenantService tenants;
    private final AuditService audit;
    public ConfigurationService(ConfigurationRepository r,TenantAccessService a,TenantService t,AuditService au){repository=r;access=a;tenants=t;audit=au;}
    public Catalog catalog(){var c=access.context(Permission.CONFIG_READ);return new Catalog(c.permissions().contains(Permission.CONFIG_MANAGE),List.copyOf(DEFINITIONS.values()));}
    public List<Resolved> resolved(){var c=access.context(Permission.CONFIG_READ);return DEFINITIONS.keySet().stream().sorted().map(k->resolve(c,k,LocalDate.now(ZoneOffset.UTC))).toList();}
    public Page<View> history(String key,String scope,int page,int size){var c=access.context(Permission.CONFIG_READ);definition(key,scope);if(scope.equals("ORGANIZATION")&&!c.permissions().contains(Permission.CONFIG_MANAGE))throw error(403,"CONFIG_ACCESS_DENIED","Only organization administrators can inspect organization configuration revisions.");return repository.findByTenantIdAndSettingKeyAndScopeAndOwnerKeyOrderByRevisionDesc(c.tenantId(),key,scope,owner(c,scope),page(page,size)).map(this::view);}
    public Validation preview(Draft input){var c=access.context(Permission.CONFIG_READ);authorize(c,input.scope());validate(input);return new Validation(true,input.value(),List.of("Valid registered value. This preview changes no settings.","Current effective value for you: "+resolve(c,input.key(),LocalDate.now(ZoneOffset.UTC)).value(),"Effective dates use UTC calendar days. Newer applicable publications win; expiry or deactivation inherits the parent default."));}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View draft(Draft input){var c=tenants.lockForOperation(Permission.CONFIG_READ);authorize(c,input.scope());validate(input);
        var latest=repository.findFirstByTenantIdAndSettingKeyAndScopeAndOwnerKeyOrderByRevisionDesc(c.tenantId(),input.key(),input.scope(),owner(c,input.scope()));
        int next=latest.map(r->r.getRevision()+1).orElse(1);if(next>10000)throw error(422,"CONFIG_LIMIT","Configuration history limit reached.");
        var r=new ConfigurationRevision();r.setTenantId(c.tenantId());r.setSettingKey(input.key());r.setScope(input.scope());r.setOwnerKey(owner(c,input.scope()));r.setRevision(next);r.setState("DRAFT");r.setSettingValue(input.value());r.setReason(input.reason().trim());r.setEffectiveFrom(input.effectiveFrom());r.setEffectiveUntil(input.effectiveUntil());r.setActorId(c.actorId());repository.saveAndFlush(r);event(c,r,"DRAFTED");return view(r);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View publish(String id,long version){var c=tenants.lockForOperation(Permission.CONFIG_READ);var r=find(c,id);checkVersion(r,version);if(!r.getState().equals("DRAFT"))throw error(409,"CONFIG_STATE","Only drafts can be published.");
        validate(new Draft(r.getSettingKey(),r.getScope(),r.getSettingValue(),r.getReason(),r.getEffectiveFrom(),r.getEffectiveUntil()));
        // Revision order is monotonic: publishing an older draft cannot silently revert a newer publication.
        var latest=repository.findFirstByTenantIdAndSettingKeyAndScopeAndOwnerKeyAndPublishedAtIsNotNullOrderByRevisionDesc(c.tenantId(),r.getSettingKey(),r.getScope(),r.getOwnerKey());
        if(latest.isPresent()&&latest.get().getRevision()>r.getRevision())throw error(409,"CONFIG_STALE_DRAFT","A newer revision was published. Copy this value into a new draft to restore it explicitly.");
        if(r.getEffectiveUntil()!=null&&r.getEffectiveUntil().isBefore(LocalDate.now(ZoneOffset.UTC)))throw error(422,"CONFIG_EXPIRED","An expired configuration cannot be published.");
        r.setState("PUBLISHED");r.setPublishedAt(Instant.now());repository.flush();event(c,r,"PUBLISHED");return view(r);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View retire(String id,long version){var c=tenants.lockForOperation(Permission.CONFIG_READ);var r=find(c,id);checkVersion(r,version);if(!r.getState().equals("PUBLISHED"))throw error(409,"CONFIG_STATE","Only published revisions can be deactivated.");r.setState("RETIRED");r.setRetiredAt(Instant.now());repository.flush();event(c,r,"RETIRED");return view(r);}
    private Resolved resolve(TenantAccessService.Context c,String key,LocalDate date){var d=DEFINITIONS.get(key);Resolved result=new Resolved(key,d.defaultValue(),"SYSTEM",null,null);
        for(String scope:List.of("ORGANIZATION","USER")){var candidate=repository.findFirstByTenantIdAndSettingKeyAndScopeAndOwnerKeyAndPublishedAtIsNotNullAndEffectiveFromLessThanEqualOrderByRevisionDesc(c.tenantId(),key,scope,owner(c,scope),date);
            if(candidate.isPresent()){var r=candidate.get();if(r.getState().equals("PUBLISHED")&&(r.getEffectiveUntil()==null||!date.isAfter(r.getEffectiveUntil())))result=new Resolved(key,r.getSettingValue(),scope,r.getId(),r.getRevision());}}
        return result;}
    private ConfigurationRevision find(TenantAccessService.Context c,String id){var r=repository.findByTenantIdAndId(c.tenantId(),id).orElseThrow(()->error(404,"CONFIG_NOT_FOUND","Configuration revision not found."));if(r.getScope().equals("USER")&&!r.getOwnerKey().equals(c.actorId()))throw error(404,"CONFIG_NOT_FOUND","Configuration revision not found.");authorize(c,r.getScope());return r;}
    private void authorize(TenantAccessService.Context c,String scope){if(!Set.of("ORGANIZATION","USER").contains(scope))throw error(422,"CONFIG_SCOPE","Choose organization or personal scope.");if(scope.equals("ORGANIZATION")&&!c.permissions().contains(Permission.CONFIG_MANAGE))throw error(403,"CONFIG_ACCESS_DENIED","Only organization administrators can change organization settings.");}
    private Definition definition(String key,String scope){var d=DEFINITIONS.get(key);if(d==null)throw error(422,"CONFIG_KEY","Unknown configuration key. Financial and security controls cannot be added as arbitrary settings.");if(!d.scopes().contains(scope))throw error(422,"CONFIG_SCOPE","This setting does not allow that scope.");return d;}
    private void validate(Draft input){var d=definition(input.key(),input.scope());if(input.effectiveFrom().getYear()<1000||input.effectiveFrom().getYear()>9999||(input.effectiveUntil()!=null&&(input.effectiveUntil().getYear()<1000||input.effectiveUntil().getYear()>9999)))throw error(422,"CONFIG_DATES","Use dates between years 1000 and 9999.");if(!d.choices().contains(input.value()))throw error(422,"CONFIG_VALUE","Choose one of: "+String.join(", ",d.choices()));if(input.reason().isBlank())throw error(422,"CONFIG_REASON","Describe the reason for the change.");if(input.effectiveUntil()!=null&&input.effectiveUntil().isBefore(input.effectiveFrom()))throw error(422,"CONFIG_DATES","Effective end must be on or after start.");}
    private String owner(TenantAccessService.Context c,String scope){return scope.equals("USER")?c.actorId():"";}
    private void checkVersion(ConfigurationRevision r,long version){if(r.getVersion()!=version)throw error(409,"CONFIG_VERSION","This revision changed. Reload before continuing.");}
    private void event(TenantAccessService.Context c,ConfigurationRevision r,String action){audit.record(c.tenantId(),c.actorId(),"CONFIG_"+action,"CONFIGURATION",r.getId(),"key="+r.getSettingKey()+";scope="+r.getScope()+";revision="+r.getRevision());}
    private View view(ConfigurationRevision r){return new View(r.getId(),r.getSettingKey(),r.getScope(),r.getRevision(),r.getState(),r.getSettingValue(),r.getReason(),r.getEffectiveFrom(),r.getEffectiveUntil(),r.getActorId(),r.getCreatedAt(),r.getPublishedAt(),r.getRetiredAt(),r.getVersion());}
    private PageRequest page(int page,int size){if(page<0||size<1||size>100)throw error(422,"INVALID_PAGE","Page must be nonnegative and size between 1 and 100.");return PageRequest.of(page,size);}
    private ApiException error(int status,String code,String text){return new ApiException(HttpStatus.valueOf(status),code,text);}
}
