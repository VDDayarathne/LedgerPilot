package com.ledgerpilot.ledgerpilot_backend.expenses.api;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseForms;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.FormContracts.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;

@RestController @RequestMapping("/api/v1/expense-forms")
public class ExpenseFormController {
    private final ExpenseForms forms;public ExpenseFormController(ExpenseForms f){forms=f;}
    @GetMapping("/current")public Current current(){return forms.current();}
    @GetMapping public Page<View> history(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="15")int size){return forms.history(page,size);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED)public View draft(@Valid @RequestBody Draft input){return forms.draft(input);}
    @PostMapping("/preview")public Evaluation preview(@Valid @RequestBody Preview input){return forms.preview(input);}
    @PostMapping("/{id}/publish")public View publish(@PathVariable String id,@Valid @RequestBody Transition input){return forms.transition(id,input,true);}
    @PostMapping("/{id}/deactivate")public View deactivate(@PathVariable String id,@Valid @RequestBody Transition input){return forms.transition(id,input,false);}
}
