package com.ledgerpilot.ledgerpilot_backend.accounting.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity @Table(name = "accounting_periods")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountingPeriod extends BaseEntity {
    @Column(nullable = false, columnDefinition = "char(36)", updatable = false)
    private String tenantId;
    @Column(nullable = false, length = 100, updatable = false)
    private String name;
    @Column(nullable = false, updatable = false)
    private LocalDate startDate;
    @Column(nullable = false, updatable = false)
    private LocalDate endDate;
    @Column(nullable = false)
    private boolean closed;

    public AccountingPeriod(String tenantId, String name, LocalDate start, LocalDate end) {
        this.tenantId = tenantId; this.name = name; startDate = start; endDate = end;
    }
    public void setClosed(boolean value) { closed = value; }
}
