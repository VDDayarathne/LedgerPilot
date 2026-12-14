package com.ledgerpilot.ledgerpilot_backend.authorization;

import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.common.security.CurrentUser;
import com.ledgerpilot.ledgerpilot_backend.tenant.domain.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.persistence.MembershipRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class TenantAccessService {
    private final CurrentUser current;
    private final MembershipRepository memberships;
    private final com.ledgerpilot.ledgerpilot_backend.auth.application.MfaService mfa;
    private final boolean requireMfa;

    public TenantAccessService(CurrentUser c, MembershipRepository m, com.ledgerpilot.ledgerpilot_backend.auth.application.MfaService mf, @org.springframework.beans.factory.annotation.Value("${app.security.require-privileged-mfa:false}") boolean enforce) {
        mfa=mf;requireMfa=enforce;
        current = c;
        memberships = m;
    }

    public Membership require(Permission p) {
        String tid = current.tenantId();
        if (tid == null)
            throw new ApiException(HttpStatus.FORBIDDEN, "TENANT_REQUIRED", "Select an organization first.");
        Membership m = memberships.findByTenantIdAndUserId(tid, current.id()).filter(x -> x.getStatus() == MembershipStatus.ACTIVE && x.getTenant().getStatus() == TenantStatus.ACTIVE && x.getUser().isEnabled()).orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "TENANT_ACCESS_DENIED", "Organization access denied."));
        if(requireMfa && java.util.Set.of(Role.OWNER,Role.ADMIN,Role.ACCOUNTANT,Role.APPROVER).contains(m.getRole()) && !mfa.sessionVerified(current.id(),current.sessionId()))
            throw new ApiException(HttpStatus.FORBIDDEN,"MFA_ENROLLMENT_REQUIRED","Enable MFA in Profile & security and sign in with a second factor.");
        if (!m.getRole().permissions().contains(p))
            throw new ApiException(HttpStatus.FORBIDDEN, "PERMISSION_DENIED", "You do not have permission for this action.");
        return m;
    }

    public record Context(String tenantId, String actorId, String baseCurrency, java.util.Set<Permission> permissions) {}

    public Context context(Permission permission) {
        var membership = require(permission);
        return new Context(membership.getTenant().getId(), current.id(), membership.getTenant().getBaseCurrency(), java.util.Set.copyOf(membership.getRole().permissions()));
    }

    public boolean backgroundAllowed(String tenantId, String actorId, Permission permission) {
        return memberships.findByTenantIdAndUserId(tenantId, actorId)
                .filter(m -> m.getStatus() == MembershipStatus.ACTIVE && m.getTenant().getStatus() == TenantStatus.ACTIVE && m.getUser().isEnabled())
                .map(m -> m.getRole().permissions().contains(permission)).orElse(false);
    }
}
