package com.ledgerpilot.ledgerpilot_backend.reconciliation.api;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.application.*;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.application.BankContracts.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
@RestController @RequestMapping("/api/v1")
public class BankController {
    private final BankService banks;private final BankImportService imports;private final ReconciliationService matches;
    public BankController(BankService b,BankImportService i,ReconciliationService r){banks=b;imports=i;matches=r;}
    @GetMapping("/banking/configuration")public Configuration configuration(){return banks.configuration();}
    @GetMapping("/banking/csv-template")public ResponseEntity<byte[]> template(){var config=banks.configuration();return attachment("ledgerpilot-bank-template.csv",(BankCsv.HEADER+"\r\nDEMO-001,2026-12-16,Synthetic bank movement,DEMO,-118.00,"+config.baseCurrency()+"\r\n").getBytes(StandardCharsets.UTF_8));}
    @GetMapping("/bank-accounts")public List<AccountView> list(){return banks.list();}
    @PostMapping("/bank-accounts")public ResponseEntity<AccountView> create(@Valid @RequestBody CreateAccount r){var a=banks.create(r);return ResponseEntity.created(URI.create("/api/v1/bank-accounts/"+a.id())).body(a);}
    @PatchMapping("/bank-accounts/{bank}")public AccountView state(@PathVariable String bank,@Valid @RequestBody AccountState r){return banks.state(bank,r);}
    @GetMapping("/bank-accounts/{bank}/imports")public Page<ImportView> imports(@PathVariable String bank,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestParam(defaultValue="")String sort){return imports.list(bank,page,size,sort);}
    @PostMapping(value="/bank-accounts/{bank}/imports",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)public ResponseEntity<ImportDetail> preview(@PathVariable String bank,@RequestPart("file")MultipartFile file){var i=imports.preview(bank,file);return ResponseEntity.created(URI.create("/api/v1/bank-accounts/"+bank+"/imports/"+i.bankImport().id())).body(i);}
    @GetMapping("/bank-accounts/{bank}/imports/{id}")public ImportDetail detail(@PathVariable String bank,@PathVariable String id){return imports.detail(bank,id);}
    @PostMapping("/bank-accounts/{bank}/imports/{id}/commit")public ImportDetail commit(@PathVariable String bank,@PathVariable String id,@Valid @RequestBody Commit r){return imports.commit(bank,id,r);}
    @GetMapping("/bank-accounts/{bank}/imports/{id}/source")public ResponseEntity<byte[]> source(@PathVariable String bank,@PathVariable String id){var original=imports.original(bank,id);return attachment(original.filename(),original.bytes());}
    @GetMapping("/bank-accounts/{bank}/transactions")public Page<TransactionView> transactions(@PathVariable String bank,@RequestParam(defaultValue="")String q,@RequestParam(required=false)LocalDate fromDate,@RequestParam(required=false)LocalDate toDate,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestParam(defaultValue="")String sort){return matches.transactions(bank,q,fromDate,toDate,page,size,sort);}
    @GetMapping("/bank-accounts/{bank}/ledger-lines")public Page<LedgerLine> ledger(@PathVariable String bank,@RequestParam(required=false)LocalDate fromDate,@RequestParam(required=false)LocalDate toDate,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestParam(defaultValue="")String sort){return matches.ledger(bank,fromDate,toDate,page,size,sort);}
    @GetMapping("/bank-accounts/{bank}/transactions/{id}/suggestions")public Suggestions suggestions(@PathVariable String bank,@PathVariable String id,@RequestParam(defaultValue="7")int windowDays){return matches.suggestions(bank,id,windowDays);}
    @GetMapping("/bank-accounts/{bank}/reconciliations")public Page<GroupView> groups(@PathVariable String bank,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return matches.groups(bank,page,size);}
    @GetMapping("/bank-accounts/{bank}/reconciliations/{id}")public GroupDetail group(@PathVariable String bank,@PathVariable String id){return matches.detail(bank,id);}
    @PostMapping("/bank-accounts/{bank}/reconciliations")public ResponseEntity<GroupView> confirm(@PathVariable String bank,@RequestHeader("Idempotency-Key")String key,@Valid @RequestBody Confirm r){var g=matches.confirm(bank,key,r);return ResponseEntity.created(URI.create("/api/v1/bank-accounts/"+bank+"/reconciliations/"+g.id())).body(g);}
    @PostMapping("/bank-accounts/{bank}/reconciliations/{id}/unmatch")public GroupView unmatch(@PathVariable String bank,@PathVariable String id,@Valid @RequestBody Unmatch r){return matches.unmatch(bank,id,r);}
    @GetMapping("/bank-accounts/{bank}/summary")public Summary summary(@PathVariable String bank,@RequestParam(required=false)LocalDate fromDate,@RequestParam(required=false)LocalDate toDate){return matches.summary(bank,fromDate,toDate);}
    @GetMapping("/bank-accounts/{bank}/export")public ResponseEntity<byte[]> export(@PathVariable String bank,@RequestParam(required=false)LocalDate fromDate,@RequestParam(required=false)LocalDate toDate){return attachment("ledgerpilot-bank-reconciliation.csv",matches.export(bank,fromDate,toDate).getBytes(StandardCharsets.UTF_8));}
    private ResponseEntity<byte[]> attachment(String name,byte[] bytes){return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(name,StandardCharsets.UTF_8).build().toString()).header("Cache-Control","no-store").header("X-Content-Type-Options","nosniff").header("Content-Security-Policy","sandbox").contentType(new MediaType("text","csv",StandardCharsets.UTF_8)).body(bytes);}
}
