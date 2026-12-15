package com.ledgerpilot.ledgerpilot_backend.authorization;

import java.util.*;

public enum Role {
    OWNER, ADMIN, ACCOUNTANT, APPROVER, EMPLOYEE, VIEWER;

    public Set<Permission> permissions() {
        var result = basePermissions();
        result.add(Permission.MASTER_READ);
        result.add(Permission.CONFIG_READ);
        if (this == OWNER || this == ADMIN) { result.add(Permission.MASTER_MANAGE); result.add(Permission.CONFIG_MANAGE); }
        return result;
    }

    private Set<Permission> basePermissions() {
        return switch (this) {
            case OWNER -> {var permissions=EnumSet.allOf(Permission.class);permissions.remove(Permission.JOURNAL_POST);permissions.remove(Permission.RECONCILE);yield permissions;}
            case ADMIN -> EnumSet.of(Permission.TENANT_READ, Permission.TENANT_UPDATE, Permission.MEMBER_READ,
                    Permission.MEMBER_INVITE, Permission.MEMBER_MANAGE, Permission.AUDIT_READ);
            case ACCOUNTANT -> EnumSet.of(Permission.TENANT_READ, Permission.MEMBER_READ, Permission.LEDGER_READ, Permission.LEDGER_MANAGE,
                    Permission.DOCUMENT_READ, Permission.DOCUMENT_UPLOAD, Permission.DOCUMENT_REVIEW, Permission.DOCUMENT_READ_ALL, Permission.DOCUMENT_REVIEW_ALL,
                    Permission.EXPENSE_READ, Permission.EXPENSE_READ_ALL, Permission.EXPENSE_CREATE, Permission.EXPENSE_APPROVE, Permission.EXPENSE_CONFIGURE,
                    Permission.JOURNAL_READ, Permission.JOURNAL_MANAGE, Permission.JOURNAL_POST, Permission.BANK_READ, Permission.BANK_MANAGE, Permission.RECONCILE);
            case VIEWER -> EnumSet.of(Permission.TENANT_READ, Permission.MEMBER_READ, Permission.LEDGER_READ, Permission.DOCUMENT_READ, Permission.DOCUMENT_READ_ALL, Permission.EXPENSE_READ, Permission.EXPENSE_READ_ALL, Permission.JOURNAL_READ, Permission.BANK_READ);
            case APPROVER -> EnumSet.of(Permission.TENANT_READ, Permission.MEMBER_READ, Permission.DOCUMENT_READ, Permission.DOCUMENT_READ_ALL,
                    Permission.DOCUMENT_UPLOAD, Permission.DOCUMENT_REVIEW, Permission.DOCUMENT_REVIEW_ALL,
                    Permission.EXPENSE_READ, Permission.EXPENSE_READ_ALL, Permission.EXPENSE_CREATE, Permission.EXPENSE_APPROVE);
            case EMPLOYEE -> EnumSet.of(Permission.TENANT_READ, Permission.MEMBER_READ, Permission.DOCUMENT_READ, Permission.DOCUMENT_UPLOAD, Permission.DOCUMENT_REVIEW, Permission.EXPENSE_READ, Permission.EXPENSE_CREATE);
        };
    }
}
