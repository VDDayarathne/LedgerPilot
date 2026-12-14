package com.ledgerpilot.ledgerpilot_backend.accounting.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "ledger_accounts")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LedgerAccount extends BaseEntity {
    @Column(nullable = false, columnDefinition = "char(36)", updatable = false)
    private String tenantId;
    @Column(nullable = false, length = 20, updatable = false)
    private String code;
    @Column(nullable = false, length = 160)
    private String name;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20, updatable = false)
    private AccountType type;
    @Column(nullable = false)
    private boolean active = true;

    public LedgerAccount(String tenantId, String code, String name, AccountType type) {
        this.tenantId = tenantId; this.code = code; this.name = name; this.type = type;
    }

    public void update(String name, boolean active) { this.name = name; this.active = active; }
}
