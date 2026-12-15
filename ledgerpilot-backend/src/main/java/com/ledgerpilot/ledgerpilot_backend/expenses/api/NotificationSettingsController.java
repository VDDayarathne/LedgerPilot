package com.ledgerpilot.ledgerpilot_backend.expenses.api;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.NotificationContracts.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.net.URI;
import java.util.List;
@RestController @RequestMapping("/api/v1/notification-settings")
public class NotificationSettingsController {
    private final NotificationAutomation service;
    public NotificationSettingsController(NotificationAutomation s){service=s;}
    @GetMapping public List<Setting> settings(){return service.settings();}
    @PostMapping("/templates") public ResponseEntity<Template> publish(@Valid @RequestBody Publish input){var t=service.publish(input);return ResponseEntity.created(URI.create("/api/v1/notification-settings/templates?event="+t.definition().event())).body(t);}
    @GetMapping("/templates") public Page<Template> history(@RequestParam Event event,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return service.history(event,page,size);}
    @PostMapping("/preview") public PreviewResult preview(@Valid @RequestBody Preview input){return service.preview(input);}
    @GetMapping("/deliveries") public Page<Delivery> deliveries(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return service.deliveries(page,size);}
}
