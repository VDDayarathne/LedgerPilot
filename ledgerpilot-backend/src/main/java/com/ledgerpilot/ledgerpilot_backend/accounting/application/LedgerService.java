package com.ledgerpilot.ledgerpilot_backend.accounting.application;

import com.ledgerpilot.ledgerpilot_backend.accounting.domain.*;
import com.ledgerpilot.ledgerpilot_backend.accounting.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.TenantService;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.math.BigDecimal;
import java.time.LocalDate;

@Service
@Transactional(readOnly = true)
public class LedgerService {
    private final AccountRepository accounts;
    private final PeriodRepository periods;
    private final TaxCodeRepository taxes;
    private final TenantAccessService access;
    private final TenantService tenants;
    private final AuditService audit;

    public LedgerService(AccountRepository accounts, PeriodRepository periods, TaxCodeRepository taxes,
                         TenantAccessService access, TenantService tenants, AuditService audit) {
        this.accounts = accounts; this.periods = periods; this.taxes = taxes;
        this.access = access; this.tenants = tenants; this.audit = audit;
    }

    public record CreateAccount(@NotBlank @Pattern(regexp = "[A-Z0-9][A-Z0-9_-]{0,19}") String code,
                                @NotBlank @Size(max = 160) String name, @NotNull AccountType type) {}
    public record UpdateAccount(@NotBlank @Size(max = 160) String name, @NotNull Boolean active,
                                @NotNull @PositiveOrZero Long version) {}
    public record CreatePeriod(@NotBlank @Size(max = 100) String name, @NotNull LocalDate startDate,
                               @NotNull LocalDate endDate) {}
    public record PeriodState(@NotNull Boolean closed, @NotBlank @Size(max = 500) String reason,
                              @NotNull @PositiveOrZero Long version) {}
    public record CreateTax(@NotBlank @Pattern(regexp = "[A-Z0-9][A-Z0-9_-]{0,19}") String code,
                            @NotBlank @Size(max = 160) String name,
                            @NotBlank @Pattern(regexp = "(?:0|[1-9][0-9]{0,2})(?:\\.[0-9]{1,4})?") String rate,
                            @NotBlank @Size(max = 36) String accountId, @NotNull Boolean recoverable) {}
    public record TaxState(@NotNull Boolean active, @NotNull @PositiveOrZero Long version) {}
    public record AccountView(String id, String code, String name, AccountType type, boolean active, long version) {}
    public record PeriodView(String id, String name, LocalDate startDate, LocalDate endDate, boolean closed, long version) {}
    public record TaxView(String id, String code, String name, String rate, String accountId, boolean recoverable, boolean active, long version) {}
    public record Summary(String currency, long accounts, long activeAccounts, long openPeriods, long activeTaxCodes, boolean canManage) {}

    public Summary summary() {
        var c = access.context(Permission.LEDGER_READ);
        boolean manage = c.permissions().contains(Permission.LEDGER_MANAGE);
        return new Summary(c.baseCurrency(), accounts.countByTenantId(c.tenantId()), accounts.countByTenantIdAndActiveTrue(c.tenantId()),
                periods.countByTenantIdAndClosedFalse(c.tenantId()), taxes.countByTenantIdAndActiveTrue(c.tenantId()), manage);
    }

    public Page<AccountView> accounts(String query, AccountType type, Boolean active, int page, int size) {
        String tid = access.context(Permission.LEDGER_READ).tenantId();
        String term = "%" + query.toLowerCase(java.util.Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return accounts.search(tid, type, active, term, pagination(page, size)).map(this::view);
    }
    public Page<AccountView> accounts(String query, AccountType type, Boolean active, int page, int size, String sort) {
        String tid = access.context(Permission.LEDGER_READ).tenantId();
        String term = "%" + query.toLowerCase(java.util.Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return accounts.searchSorted(tid, type, active, term, com.ledgerpilot.ledgerpilot_backend.common.api.ListSort.apply(pagination(page, size),sort,"code,asc",java.util.Map.of("code","code","name","name","type","type","active","active"))).map(this::view);
    }

    public AccountView account(String id) { return view(account(access.context(Permission.LEDGER_READ).tenantId(), id)); }
    public AccountView bankAccount(String id,boolean requireActive){var c=access.context(Permission.BANK_READ);var a=account(c.tenantId(),id);if(!a.getType().name().equals("ASSET"))throw invalid("BANK_LEDGER_ACCOUNT_INVALID","A bank account requires an asset ledger account.");if(requireActive&&!a.isActive())throw conflict("ACCOUNT_INACTIVE","The mapped bank ledger account is inactive.");return view(a);}
    /** Posting ports remain scoped to the authenticated tenant and do not expose persistence. */
    public AccountView postingAccount(String id){var c=access.context(Permission.JOURNAL_READ);var a=account(c.tenantId(),id);if(!a.isActive())throw conflict("ACCOUNT_INACTIVE","A journal account is inactive.");return view(a);}
    public TaxView postingTax(String id){var c=access.context(Permission.JOURNAL_READ);var t=taxes.findByTenantIdAndId(c.tenantId(),id).orElseThrow(this::notFound);if(!t.isActive()||!t.isRecoverable())throw invalid("RECOVERABLE_TAX_REQUIRED","Choose an active recoverable input-tax definition.");postingAccount(t.getAccountId());return view(t);}

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AccountView create(CreateAccount r) {
        var c = tenants.lockForOperation(Permission.LEDGER_MANAGE);
        if (accounts.existsByTenantIdAndCode(c.tenantId(), r.code())) throw conflict("ACCOUNT_CODE_EXISTS", "This account code is already in use.");
        var a = accounts.saveAndFlush(new LedgerAccount(c.tenantId(), r.code(), r.name().trim(), r.type()));
        audit.record(c.tenantId(), c.actorId(), "ACCOUNT_CREATED", "ACCOUNT", a.getId(), "code=" + a.getCode() + ";type=" + a.getType());
        return view(a);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AccountView update(String id, UpdateAccount r) {
        var c = tenants.lockForOperation(Permission.LEDGER_MANAGE);
        var a = account(c.tenantId(), id);
        version(a.getVersion(), r.version());
        if (!r.active() && taxes.existsByTenantIdAndAccountIdAndActiveTrue(c.tenantId(), id))
            throw conflict("ACCOUNT_IN_USE", "Deactivate the tax codes using this account first.");
        String before = "name=" + a.getName() + ";active=" + a.isActive();
        a.update(r.name().trim(), r.active()); accounts.flush();
        audit.record(c.tenantId(), c.actorId(), "ACCOUNT_UPDATED", "ACCOUNT", id, before + " -> name=" + a.getName() + ";active=" + a.isActive());
        return view(a);
    }

    public Page<PeriodView> periods(int page, int size) {
        return periods.findAllByTenantIdOrderByStartDateDesc(access.context(Permission.LEDGER_READ).tenantId(), pagination(page, size)).map(this::view);
    }
    public Page<PeriodView> periods(int page, int size, String sort) {
        return periods.findAllByTenantId(access.context(Permission.LEDGER_READ).tenantId(), com.ledgerpilot.ledgerpilot_backend.common.api.ListSort.apply(pagination(page, size),sort,"startDate,desc",java.util.Map.of("name","name","startDate","startDate","endDate","endDate","closed","closed"))).map(this::view);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PeriodView create(CreatePeriod r) {
        var c = tenants.lockForOperation(Permission.LEDGER_MANAGE);
        if (r.endDate().isBefore(r.startDate())) throw invalid("INVALID_PERIOD", "End date must be on or after start date.");
        if (periods.existsByTenantIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(c.tenantId(), r.endDate(), r.startDate()))
            throw conflict("PERIOD_OVERLAP", "Accounting periods cannot overlap, including their boundary dates.");
        var p = periods.saveAndFlush(new AccountingPeriod(c.tenantId(), r.name().trim(), r.startDate(), r.endDate()));
        audit.record(c.tenantId(), c.actorId(), "PERIOD_CREATED", "ACCOUNTING_PERIOD", p.getId(), "start=" + p.getStartDate() + ";end=" + p.getEndDate());
        return view(p);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PeriodView periodState(String id, PeriodState r) {
        var c = tenants.lockForOperation(Permission.LEDGER_MANAGE);
        var p = periods.findByTenantIdAndId(c.tenantId(), id).orElseThrow(this::notFound);
        version(p.getVersion(), r.version());
        if (p.isClosed() == r.closed()) throw conflict("PERIOD_STATE_UNCHANGED", "The period already has this status.");
        p.setClosed(r.closed()); periods.flush();
        audit.record(c.tenantId(), c.actorId(), r.closed() ? "PERIOD_CLOSED" : "PERIOD_REOPENED", "ACCOUNTING_PERIOD", id, r.reason().trim());
        return view(p);
    }

    /** Application port for later posting: validates current permission and tenant before checking the date. */
    public PeriodView requireOpenPeriod(LocalDate date) {
        var c = access.context(Permission.LEDGER_MANAGE);
        var p = periods.findByTenantIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(c.tenantId(), date, date)
                .orElseThrow(() -> invalid("PERIOD_MISSING", "No accounting period covers this date."));
        if (p.isClosed()) throw conflict("PERIOD_CLOSED", "This accounting period is closed.");
        return view(p);
    }

    public Page<TaxView> taxes(int page, int size) {
        return taxes.findAllByTenantIdOrderByCodeAsc(access.context(Permission.LEDGER_READ).tenantId(), pagination(page, size)).map(this::view);
    }
    public Page<TaxView> taxes(int page, int size, String sort) {
        return taxes.findAllByTenantId(access.context(Permission.LEDGER_READ).tenantId(), com.ledgerpilot.ledgerpilot_backend.common.api.ListSort.apply(pagination(page, size),sort,"code,asc",java.util.Map.of("code","code","name","name","rate","rate","active","active"))).map(this::view);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TaxView create(CreateTax r) {
        var c = tenants.lockForOperation(Permission.LEDGER_MANAGE);
        BigDecimal rate = new BigDecimal(r.rate());
        if (rate.compareTo(new BigDecimal("100")) > 0) throw invalid("INVALID_TAX_RATE", "Tax rate cannot exceed 100 percent.");
        if (taxes.existsByTenantIdAndCode(c.tenantId(), r.code())) throw conflict("TAX_CODE_EXISTS", "This tax code is already in use.");
        var a = account(c.tenantId(), r.accountId());
        if (!a.isActive()) throw conflict("ACCOUNT_INACTIVE", "Choose an active account.");
        if (a.getType() != (r.recoverable() ? AccountType.ASSET : AccountType.LIABILITY))
            throw invalid("INVALID_TAX_ACCOUNT", "Recoverable tax requires an asset account; payable tax requires a liability account.");
        var tax = taxes.saveAndFlush(new TaxCode(c.tenantId(), r.code(), r.name().trim(), rate, a.getId(), r.recoverable()));
        audit.record(c.tenantId(), c.actorId(), "TAX_CODE_CREATED", "TAX_CODE", tax.getId(), "code=" + tax.getCode() + ";rate=" + tax.getRate().toPlainString() + ";account=" + a.getId());
        return view(tax);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TaxView taxState(String id, TaxState r) {
        var c = tenants.lockForOperation(Permission.LEDGER_MANAGE);
        var tax = taxes.findByTenantIdAndId(c.tenantId(), id).orElseThrow(this::notFound);
        version(tax.getVersion(), r.version());
        if (r.active() && !account(c.tenantId(), tax.getAccountId()).isActive()) throw conflict("ACCOUNT_INACTIVE", "Reactivate the mapped account first.");
        boolean before = tax.isActive();
        tax.setActive(r.active()); taxes.flush();
        audit.record(c.tenantId(), c.actorId(), "TAX_CODE_UPDATED", "TAX_CODE", id, "active=" + before + " -> " + tax.isActive());
        return view(tax);
    }

    private LedgerAccount account(String tenantId, String id) { return accounts.findByTenantIdAndId(tenantId, id).orElseThrow(this::notFound); }
    /** Narrow application port; callers supply the server-validated expense context. */
    public AccountView expenseAccount(TenantAccessService.Context context,String id) {
        if(!context.permissions().contains(Permission.EXPENSE_READ))throw new ApiException(HttpStatus.FORBIDDEN,"PERMISSION_DENIED","Expense access is required.");
        var a=account(context.tenantId(),id);
        if(!a.isActive())throw conflict("ACCOUNT_INACTIVE","The mapped account is inactive.");
        if(a.getType()!=AccountType.EXPENSE&&a.getType()!=AccountType.ASSET)throw invalid("INVALID_EXPENSE_ACCOUNT","Choose an active expense or asset account.");
        return view(a);
    }
    private PageRequest pagination(int page, int size) {
        if (page < 0 || size < 1 || size > 200) throw invalid("INVALID_PAGE", "Page must be non-negative and size between 1 and 200.");
        return PageRequest.of(page, size);
    }
    private void version(long current, long submitted) { if (current != submitted) throw conflict("STALE_VERSION", "This record changed. Reload it before trying again."); }
    private ApiException notFound() { return new ApiException(HttpStatus.NOT_FOUND, "LEDGER_RESOURCE_NOT_FOUND", "The requested record was not found."); }
    private ApiException conflict(String code, String text) { return new ApiException(HttpStatus.CONFLICT, code, text); }
    private ApiException invalid(String code, String text) { return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, code, text); }
    private AccountView view(LedgerAccount a) { return new AccountView(a.getId(), a.getCode(), a.getName(), a.getType(), a.isActive(), a.getVersion()); }
    private PeriodView view(AccountingPeriod p) { return new PeriodView(p.getId(), p.getName(), p.getStartDate(), p.getEndDate(), p.isClosed(), p.getVersion()); }
    private TaxView view(TaxCode t) { return new TaxView(t.getId(), t.getCode(), t.getName(), t.getRate().toPlainString(), t.getAccountId(), t.isRecoverable(), t.isActive(), t.getVersion()); }
}
