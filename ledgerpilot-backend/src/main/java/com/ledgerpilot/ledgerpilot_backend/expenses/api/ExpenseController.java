package com.ledgerpilot.ledgerpilot_backend.expenses.api;

import com.ledgerpilot.ledgerpilot_backend.expenses.application.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseContracts.*;
import com.ledgerpilot.ledgerpilot_backend.documents.application.DocumentService.ReviewedSource;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.time.LocalDate;

@RestController @RequestMapping("/api/v1")
public class ExpenseController {
    private final ExpenseService service;private final ExpenseSettings settings;
    public ExpenseController(ExpenseService s,ExpenseSettings config){service=s;settings=config;}
    @GetMapping("/expenses/configuration")public Configuration configuration(){return settings.configuration();}
    @PostMapping("/expense-categories")public ResponseEntity<CategoryView> category(@Valid @RequestBody CategoryCommand r){var c=settings.category(r);return ResponseEntity.created(URI.create("/api/v1/expense-categories/"+c.id())).body(c);}
    @PatchMapping("/expense-categories/{id}")public CategoryView categoryState(@PathVariable String id,@Valid @RequestBody SettingState r){return settings.categoryState(id,r);}
    @PostMapping("/expense-departments")public ResponseEntity<DepartmentView> department(@Valid @RequestBody DepartmentCommand r){var d=settings.department(r);return ResponseEntity.created(URI.create("/api/v1/expense-departments/"+d.id())).body(d);}
    @PatchMapping("/expense-departments/{id}")public DepartmentView departmentState(@PathVariable String id,@Valid @RequestBody SettingState r){return settings.departmentState(id,r);}
    @PostMapping("/expense-policies/preview")public WorkflowContracts.Preview preview(@Valid @RequestBody WorkflowContracts.PreviewCommand r){return settings.preview(r);}
    @GetMapping("/expenses/{id}/workflow-preview")public WorkflowContracts.Preview workflowPreview(@PathVariable String id){return service.workflowPreview(id);}
    @GetMapping("/expense-policies")public Page<PolicyView> policies(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return settings.policies(page,size);}
    @PostMapping("/expense-policies")public ResponseEntity<PolicyView> publish(@Valid @RequestBody PolicyCommand r){var p=settings.publish(r);return ResponseEntity.created(URI.create("/api/v1/expense-policies/"+p.id())).body(p);}
    @PatchMapping("/expense-policies/{id}")public PolicyView policyState(@PathVariable String id,@Valid @RequestBody PolicyState r){return settings.policyState(id,r);}
    @GetMapping("/expenses/sources")public Page<ReviewedSource> sources(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return service.sources(page,size);}
    @GetMapping("/expenses/summary")public Summary summary(){return service.summary();}
    @GetMapping("/expenses")public Page<ExpenseView> list(@RequestParam(defaultValue="")String status,@RequestParam(defaultValue="")String q,@RequestParam(defaultValue="")String categoryId,@RequestParam(defaultValue="")String departmentId,@RequestParam(required=false)LocalDate fromDate,@RequestParam(required=false)LocalDate toDate,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestParam(defaultValue="")String sort){return service.list(status,q,categoryId,departmentId,fromDate,toDate,page,size,sort);}
    @PostMapping("/expenses")public ResponseEntity<ExpenseView> create(@Valid @RequestBody CreateExpense r){var e=service.create(r);return ResponseEntity.created(URI.create("/api/v1/expenses/"+e.id())).body(e);}
    @GetMapping("/expenses/{id}")public Detail detail(@PathVariable String id){return service.detail(id);}
    @PutMapping("/expenses/{id}")public ExpenseView update(@PathVariable String id,@Valid @RequestBody UpdateExpense r){return service.update(id,r);}
    @PostMapping("/expenses/{id}/submit")public ExpenseView submit(@PathVariable String id,@Valid @RequestBody Action r){return service.submit(id,r);}
    @PostMapping("/expenses/{id}/cancel")public ExpenseView cancel(@PathVariable String id,@Valid @RequestBody Action r){return service.cancel(id,r);}
    @PostMapping("/expenses/{id}/reopen")public ExpenseView reopen(@PathVariable String id,@Valid @RequestBody Action r){return service.reopen(id,r);}
    @PostMapping("/expenses/{id}/decisions")public ExpenseView decide(@PathVariable String id,@Valid @RequestBody VoteCommand r){return service.decide(id,r);}
    @PostMapping("/expenses/{id}/delegations")public ExpenseView delegate(@PathVariable String id,@Valid @RequestBody DelegateCommand r){return service.delegate(id,r);}
    @GetMapping("/expense-approvals")public Page<ApprovalItem> inbox(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return service.inbox(page,size);}
    @GetMapping("/expense-notifications")public Page<NotificationView> notifications(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return service.notifications(page,size);}
    @PostMapping("/expense-notifications/{id}/read")public ResponseEntity<Void> read(@PathVariable String id){service.readNotification(id);return ResponseEntity.noContent().build();}
}
