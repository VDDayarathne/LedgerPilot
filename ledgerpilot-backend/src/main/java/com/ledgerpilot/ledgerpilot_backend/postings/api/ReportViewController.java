package com.ledgerpilot.ledgerpilot_backend.postings.api;
import com.ledgerpilot.ledgerpilot_backend.postings.application.ReportViews;
import com.ledgerpilot.ledgerpilot_backend.postings.application.ReportViews.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;
import java.net.URI;
import java.util.List;
@RestController @RequestMapping("/api/v1/ledger") @Validated
public class ReportViewController {
    private final ReportViews service;
    public ReportViewController(ReportViews s){service=s;}
    @GetMapping("/report-views") public List<View> list(){return service.list();}
    @PostMapping("/report-views") public ResponseEntity<View> create(@Valid @RequestBody Spec d){var v=service.create(d);return ResponseEntity.created(URI.create("/api/v1/ledger/report-views/"+v.id())).body(v);}
    @PutMapping("/report-views/{id}") public View update(@PathVariable String id,@Valid @RequestBody Command d){return service.update(id,d);}
    @DeleteMapping("/report-views/{id}") public ResponseEntity<Void> delete(@PathVariable String id,@RequestParam @PositiveOrZero long version){service.delete(id,version);return ResponseEntity.noContent().build();}
    @GetMapping("/activity") public Activity activity(@RequestParam String endMonth){return service.activity(endMonth);}
}
