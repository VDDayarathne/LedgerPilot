package com.ledgerpilot.ledgerpilot_backend.postings.api;
import com.ledgerpilot.ledgerpilot_backend.postings.application.*;
import com.ledgerpilot.ledgerpilot_backend.postings.application.FinancialContracts.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import java.time.LocalDate;
@RestController @RequestMapping("/api/v1/financial-settings")
public class FinancialController {
    private final FinancialSettings service;public FinancialController(FinancialSettings s){service=s;}
    @GetMapping public Status status(){return service.status();}
    @GetMapping("/numbering")public Page<Numbering> history(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="15")int size){return service.numberHistory(page,size);}
    @PostMapping("/numbering") @ResponseStatus(HttpStatus.CREATED)public Numbering numbering(@Valid @RequestBody NumberingCommand input){return service.publishNumbering(input);}
    @GetMapping("/mapping-rules")public Page<Rule> rules(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="15")int size){return service.rules(page,size);}
    @PostMapping("/mapping-rules") @ResponseStatus(HttpStatus.CREATED)public Rule publish(@Valid @RequestBody PublishRule input){return service.publishRule(input);}
    @PatchMapping("/mapping-rules/{id}")public Rule state(@PathVariable String id,@Valid @RequestBody RuleState input){return service.state(id,input);}
    @GetMapping("/mapping-preview")public MappingPreview preview(@RequestParam String expenseId,@RequestParam LocalDate accountingDate){return service.preview(expenseId,accountingDate);}
}
