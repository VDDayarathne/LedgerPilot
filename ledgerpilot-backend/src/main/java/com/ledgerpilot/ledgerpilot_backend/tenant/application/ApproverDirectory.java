package com.ledgerpilot.ledgerpilot_backend.tenant.application;

import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.tenant.domain.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.persistence.MembershipRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service @Transactional(readOnly=true)
public class ApproverDirectory {
    private final MembershipRepository memberships;
    public ApproverDirectory(MembershipRepository m){memberships=m;}
    public record Person(String userId,String name,Role role){}
    public List<Person> eligible(String tenantId,Role role,List<String> ids) {
        var members=memberships.findAllByTenantId(tenantId,PageRequest.of(0,201));
        if(members.getTotalElements()>200)throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"APPROVER_DIRECTORY_LIMIT","This local workflow supports up to 200 organization members.");
        return members.stream().filter(m->m.getStatus()==MembershipStatus.ACTIVE&&m.getTenant().getStatus()==TenantStatus.ACTIVE&&m.getUser().isEnabled())
                .filter(m->m.getRole().permissions().contains(Permission.EXPENSE_APPROVE))
                .filter(m->role==null||m.getRole()==role).filter(m->ids==null||ids.isEmpty()||ids.contains(m.getUser().getId()))
                .map(m->new Person(m.getUser().getId(),m.getUser().getDisplayName(),m.getRole())).toList();
    }
    public List<Person> submitters(String tenantId){
        var members=memberships.findAllByTenantId(tenantId,PageRequest.of(0,201));
        if(members.getTotalElements()>200)throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"APPROVER_DIRECTORY_LIMIT","This local workflow supports up to 200 organization members.");
        return members.stream().filter(m->m.getStatus()==MembershipStatus.ACTIVE&&m.getTenant().getStatus()==TenantStatus.ACTIVE&&m.getUser().isEnabled()&&m.getRole().permissions().contains(Permission.EXPENSE_CREATE)).map(m->new Person(m.getUser().getId(),m.getUser().getDisplayName(),m.getRole())).toList();
    }
    public Optional<Person> person(String tenantId,String userId) {
        return memberships.findByTenantIdAndUserId(tenantId,userId)
                .filter(m->m.getStatus()==MembershipStatus.ACTIVE&&m.getTenant().getStatus()==TenantStatus.ACTIVE&&m.getUser().isEnabled())
                .map(m->new Person(m.getUser().getId(),m.getUser().getDisplayName(),m.getRole()));
    }
}
