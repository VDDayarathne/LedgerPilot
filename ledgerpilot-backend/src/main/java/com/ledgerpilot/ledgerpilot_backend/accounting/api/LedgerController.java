package com.ledgerpilot.ledgerpilot_backend.accounting.api;

import com.ledgerpilot.ledgerpilot_backend.accounting.application.LedgerService;
import com.ledgerpilot.ledgerpilot_backend.accounting.application.LedgerService.*;
import com.ledgerpilot.ledgerpilot_backend.accounting.domain.AccountType;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;

@RestController @RequestMapping("/api/v1/ledger")
public class LedgerController {
    private final LedgerService service;
    public LedgerController(LedgerService service) { this.service = service; }

    @GetMapping("/summary") public Summary summary() { return service.summary(); }
    @GetMapping("/accounts") public Page<AccountView> accounts(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) AccountType type, @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size, @RequestParam(defaultValue = "") String sort) {
        return service.accounts(q, type, active, page, size, sort);
    }
    @GetMapping("/accounts/{id}") public AccountView account(@PathVariable String id) { return service.account(id); }
    @PostMapping("/accounts") public ResponseEntity<AccountView> create(@Valid @RequestBody CreateAccount r) {
        var a = service.create(r); return ResponseEntity.created(URI.create("/api/v1/ledger/accounts/" + a.id())).body(a);
    }
    @PutMapping("/accounts/{id}") public AccountView update(@PathVariable String id, @Valid @RequestBody UpdateAccount r) { return service.update(id, r); }
    @GetMapping("/periods") public Page<PeriodView> periods(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size, @RequestParam(defaultValue = "") String sort) { return service.periods(page, size, sort); }
    @GetMapping("/periods/check") public PeriodView check(@RequestParam java.time.LocalDate date) { return service.requireOpenPeriod(date); }
    @PostMapping("/periods") public ResponseEntity<PeriodView> create(@Valid @RequestBody CreatePeriod r) {
        var p = service.create(r); return ResponseEntity.created(URI.create("/api/v1/ledger/periods/" + p.id())).body(p);
    }
    @PatchMapping("/periods/{id}") public PeriodView state(@PathVariable String id, @Valid @RequestBody PeriodState r) { return service.periodState(id, r); }
    @GetMapping("/tax-codes") public Page<TaxView> taxes(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size, @RequestParam(defaultValue = "") String sort) { return service.taxes(page, size, sort); }
    @PostMapping("/tax-codes") public ResponseEntity<TaxView> create(@Valid @RequestBody CreateTax r) {
        var t = service.create(r); return ResponseEntity.created(URI.create("/api/v1/ledger/tax-codes/" + t.id())).body(t);
    }
    @PatchMapping("/tax-codes/{id}") public TaxView state(@PathVariable String id, @Valid @RequestBody TaxState r) { return service.taxState(id, r); }
}
