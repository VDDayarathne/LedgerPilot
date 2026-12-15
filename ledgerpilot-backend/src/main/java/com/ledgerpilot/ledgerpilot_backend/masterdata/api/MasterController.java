package com.ledgerpilot.ledgerpilot_backend.masterdata.api;

import com.ledgerpilot.ledgerpilot_backend.masterdata.application.MasterService;
import com.ledgerpilot.ledgerpilot_backend.masterdata.domain.MasterKind;
import com.ledgerpilot.ledgerpilot_backend.masterdata.api.MasterContracts.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.util.List;

@RestController @RequestMapping("/api/v1/master-data")
public class MasterController {
    private final MasterService service;
    public MasterController(MasterService s){service=s;}
    @GetMapping("/catalog") public Catalog catalog(){return service.catalog();}
    @GetMapping public Page<View> list(@RequestParam MasterKind kind,@RequestParam(defaultValue="")String q,@RequestParam(defaultValue="")String state,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestParam(defaultValue="")String sort){return service.list(kind,q,state,page,size,sort);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public View create(@Valid @RequestBody Create input){return service.create(input);}
    @PostMapping("/import") public List<View> importRecords(@Valid @RequestBody Import input){return service.importRecords(input);}
    @GetMapping("/{id}") public View detail(@PathVariable String id){return service.detail(id);}
    @PutMapping("/{id}") public View update(@PathVariable String id,@Valid @RequestBody Update input){return service.update(id,input);}
    @GetMapping("/{id}/history") public Page<History> history(@PathVariable String id,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return service.history(id,page,size);}
}
