package com.ledgerpilot.ledgerpilot_backend.accounting.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity @Table(name = "tax_codes")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TaxCode extends BaseEntity {
    @Column(nullable = false, columnDefinition = "char(36)", updatable = false)
    private String tenantId;
    @Column(nullable = false, length = 20, updatable = false)
    private String code;
    @Column(nullable = false, length = 160, updatable = false)
    private String name;
    @Column(nullable = false, precision = 7, scale = 4, updatable = false)
    private BigDecimal rate;
    @Column(nullable = false, columnDefinition = "char(36)", updatable = false)
    private String accountId;
    @Column(nullable = false, updatable = false)
    private boolean recoverable;
    @Column(nullable = false)
    private boolean active = true;

    public TaxCode(String tenantId, String code, String name, BigDecimal rate, String accountId, boolean recoverable) {
        this.tenantId = tenantId; this.code = code; this.name = name; this.rate = rate;
        this.accountId = accountId; this.recoverable = recoverable;
    }
    public void setActive(boolean value) { active = value; }
}
