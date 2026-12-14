package com.ledgerpilot.ledgerpilot_backend.postings.api;
import com.ledgerpilot.ledgerpilot_backend.postings.application.*;
import com.ledgerpilot.ledgerpilot_backend.postings.application.JournalContracts.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseService.ApprovedSource;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseContracts.ExpenseView;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
@RestController @RequestMapping("/api/v1")
public class JournalController {
    private final JournalService service;
    public JournalController(JournalService s){service=s;}
    @GetMapping("/journals/configuration")public Configuration configuration(){return service.configuration();}
    @GetMapping("/journals/sources")public Page<ExpenseView> sources(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return service.sources(page,size);}
    @GetMapping("/journals/sources/{id}")public ApprovedSource source(@PathVariable String id){return service.source(id);}
    @GetMapping("/journals")public Page<View> list(@RequestParam(defaultValue="")String status,@RequestParam(defaultValue="")String expenseId,@RequestParam(required=false)LocalDate fromDate,@RequestParam(required=false)LocalDate toDate,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestParam(defaultValue="")String sort){return service.list(status,expenseId,fromDate,toDate,page,size,sort);}
    @PostMapping("/journals")public ResponseEntity<View> create(@Valid @RequestBody Create r){var j=service.create(r);return ResponseEntity.created(URI.create("/api/v1/journals/"+j.id())).body(j);}
    @GetMapping("/journals/{id}")public Detail detail(@PathVariable String id){return service.detail(id);}
    @PutMapping("/journals/{id}")public View edit(@PathVariable String id,@Valid @RequestBody Edit r){return service.edit(id,r);}
    @PostMapping("/journals/{id}/review")public View review(@PathVariable String id,@Valid @RequestBody Action r){return service.review(id,r);}
    @PostMapping("/journals/{id}/reject")public View reject(@PathVariable String id,@Valid @RequestBody Action r){return service.reject(id,r);}
    @PostMapping("/journals/{id}/reopen")public View reopen(@PathVariable String id,@Valid @RequestBody Action r){return service.reopen(id,r);}
    @PostMapping("/journals/{id}/post")public View post(@PathVariable String id,@Valid @RequestBody Action r){return service.post(id,r);}
    @PostMapping("/journals/{id}/reversals")public ResponseEntity<View> reversal(@PathVariable String id,@Valid @RequestBody Reversal r){var j=service.reversal(id,r);return ResponseEntity.created(URI.create("/api/v1/journals/"+j.id())).body(j);}
    @PutMapping("/journals/{id}/reversal-draft")public View editReversal(@PathVariable String id,@Valid @RequestBody Reversal r){return service.editReversal(id,r);}
    @GetMapping("/ledger/trial-balance")public TrialBalance balance(@RequestParam(required=false)LocalDate fromDate,@RequestParam(required=false)LocalDate toDate){return service.trialBalance(fromDate,toDate);}
    @GetMapping("/ledger/journal-export")public ResponseEntity<byte[]> export(@RequestParam(required=false)LocalDate fromDate,@RequestParam(required=false)LocalDate toDate){return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=ledgerpilot-posted-journal-lines.csv").header("Cache-Control","no-store").contentType(new MediaType("text","csv",StandardCharsets.UTF_8)).body(service.export(fromDate,toDate).getBytes(StandardCharsets.UTF_8));}
}
