package com.ledgerpilot.ledgerpilot_backend.reconciliation.application;
import com.ledgerpilot.ledgerpilot_backend.accounting.application.LedgerService;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.BankAccount;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence.BankAccountRepository;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.LocalDate;
import java.util.*;
import static com.ledgerpilot.ledgerpilot_backend.reconciliation.application.BankContracts.*;
@Service @Transactional(readOnly=true)
public class BankService {
    private final BankAccountRepository accounts;private final LedgerService ledger;private final TenantAccessService access;private final TenantService tenants;private final ApproverDirectory people;private final AuditService audit;
    public BankService(BankAccountRepository a,LedgerService l,TenantAccessService c,TenantService t,ApproverDirectory p,AuditService au){accounts=a;ledger=l;access=c;tenants=t;people=p;audit=au;}
    public Configuration configuration(){var c=access.context(Permission.BANK_READ);return new Configuration(c.baseCurrency(),c.permissions().contains(Permission.BANK_MANAGE),c.permissions().contains(Permission.RECONCILE));}
    public List<AccountView> list(){return accounts.findAllByTenantIdOrderByName(access.context(Permission.BANK_READ).tenantId()).stream().map(this::view).toList();}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public AccountView create(CreateAccount r){var c=tenants.lockForOperation(Permission.BANK_MANAGE);actorName(c);if(!r.currency().equals(c.baseCurrency()))throw error(422,"BANK_CURRENCY_UNSUPPORTED","Use the organization base currency; FX reconciliation is not supported.");var ledgerAccount=ledger.bankAccount(r.ledgerAccountId(),true);var existing=accounts.findByTenantIdAndLedgerAccountId(c.tenantId(),r.ledgerAccountId());if(existing.isPresent()){var a=existing.get();if(a.getName().equals(r.name().strip())&&Objects.equals(a.getLastFour(),r.lastFour())&&a.getCurrency().equals(r.currency()))return view(a);throw error(409,"BANK_LEDGER_ALREADY_MAPPED","This ledger account already has a bank record. Open that record instead.");}if(accounts.findAllByTenantIdOrderByName(c.tenantId()).size()>=100)throw error(422,"BANK_ACCOUNT_LIMIT","This local workflow supports up to 100 bank account records.");var a=new BankAccount();a.setTenantId(c.tenantId());a.setName(r.name().strip());a.setLastFour(r.lastFour());a.setCurrency(r.currency());a.setLedgerAccountId(r.ledgerAccountId());a.setLedgerCode(ledgerAccount.code());a=accounts.saveAndFlush(a);audit.record(c.tenantId(),c.actorId(),"BANK_ACCOUNT_CREATED","BANK_ACCOUNT",a.getId(),"ledger="+a.getLedgerAccountId());return view(a);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public AccountView state(String id,AccountState r){var locked=lock(id,Permission.BANK_MANAGE);var a=locked.account();version(a.getVersion(),r.version());if(r.active())ledger.bankAccount(a.getLedgerAccountId(),true);a.setName(r.name().strip());a.setActive(r.active());changed(a);audit.record(a.getTenantId(),locked.context().actorId(),"BANK_ACCOUNT_UPDATED","BANK_ACCOUNT",id,"active="+a.isActive());return view(a);}
    public record Locked(TenantAccessService.Context context,BankAccount account){}
    public Locked lock(String id,Permission permission){var c=tenants.lockForOperation(permission);actorName(c);return new Locked(c,accounts.lock(c.tenantId(),id).orElseThrow(BankService::notFound));}
    public BankAccount read(String id){return accounts.findByTenantIdAndId(access.context(Permission.BANK_READ).tenantId(),id).orElseThrow(BankService::notFound);}
    public void active(BankAccount a){if(!a.isActive())throw error(409,"BANK_ACCOUNT_INACTIVE","Reactivate the bank record before importing or confirming matches.");ledger.bankAccount(a.getLedgerAccountId(),true);}
    public void changed(BankAccount a){a.setActivitySequence(a.getActivitySequence()+1);accounts.flush();}
    public AccountView view(BankAccount a){return new AccountView(a.getId(),a.getName(),a.getLastFour()==null?null:"•••• "+a.getLastFour(),a.getCurrency(),a.getLedgerAccountId(),a.getLedgerCode(),a.isActive(),a.getVersion());}
    public String actorName(TenantAccessService.Context c){return people.person(c.tenantId(),c.actorId()).orElseThrow(()->error(403,"BANK_ACCESS_DENIED","Active membership is required.")).name();}
    public static void version(long actual,long expected){if(actual!=expected)throw error(409,"STALE_VERSION","This record changed. Reload before continuing.");}
    public static PageRequest page(int p,int s){if(p<0||s<1||s>100)throw error(422,"INVALID_PAGE","Use nonnegative page and size 1–100.");return PageRequest.of(p,s);}
    public static void range(LocalDate from,LocalDate to){if(from!=null&&to!=null&&to.isBefore(from))throw error(422,"DATE_RANGE_INVALID","End date precedes start date.");}
    public static ApiException notFound(){return error(404,"BANK_RESOURCE_NOT_FOUND","The requested bank resource was not found.");}
    public static ApiException error(int code,String name,String message){return new ApiException(HttpStatus.valueOf(code),name,message);}
}
