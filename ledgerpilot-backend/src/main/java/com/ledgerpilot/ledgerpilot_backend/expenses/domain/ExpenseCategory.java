package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="expense_categories") @Getter @Setter @NoArgsConstructor
public class ExpenseCategory extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,length=20,updatable=false) private String code;
    @Column(nullable=false,length=120) private String name;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String accountId;
    @Column(nullable=false) private boolean active=true;
    public ExpenseCategory(String tenant,String code,String name,String account){tenantId=tenant;this.code=code;this.name=name;accountId=account;}
}
