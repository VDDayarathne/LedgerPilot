package com.ledgerpilot.ledgerpilot_backend.configuration.api;
import com.ledgerpilot.ledgerpilot_backend.configuration.application.ConfigurationService;
import com.ledgerpilot.ledgerpilot_backend.configuration.api.ConfigurationContracts.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.List;

@RestController @RequestMapping("/api/v1/configuration")
public class ConfigurationController {
    private final ConfigurationService service;
    public ConfigurationController(ConfigurationService s){service=s;}
    @GetMapping("/catalog") public Catalog catalog(){return service.catalog();}
    @GetMapping("/resolved") public List<Resolved> resolved(){return service.resolved();}
    @GetMapping public Page<View> history(@RequestParam String key,@RequestParam String scope,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="15")int size){return service.history(key,scope,page,size);}
    @PostMapping("/preview") public Validation preview(@Valid @RequestBody Draft input){return service.preview(input);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public View draft(@Valid @RequestBody Draft input){return service.draft(input);}
    @PostMapping("/{id}/publish") public View publish(@PathVariable String id,@Valid @RequestBody Transition input){return service.publish(id,input.version());}
    @PostMapping("/{id}/deactivate") public View retire(@PathVariable String id,@Valid @RequestBody Transition input){return service.retire(id,input.version());}
}
