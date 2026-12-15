package com.ledgerpilot.ledgerpilot_backend.expenses.application;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
public final class NotificationContracts {
    public enum Event {
        ASSIGNED("An expense is waiting for your approval.","The current workflow assignee"),
        DELEGATED("An approval slot was delegated to you.","The validated delegate"),
        APPROVED("Your expense completed its approval workflow.","The expense submitter"),
        REJECTED("Your expense was rejected. Read the review comment.","The expense submitter"),
        CHANGES_REQUESTED("More information was requested for your expense.","The expense submitter"),
        REMINDER("Reminder: an expense is still waiting for your approval.","The currently eligible pending approver");
        public final String message,recipient;
        Event(String message,String recipient){this.message=message;this.recipient=recipient;}
    }
    public record Definition(@NotNull Event event,boolean enabled,@NotBlank @Size(max=400) String body,@Valid FormContracts.Conditions conditions){}
    public record Publish(@NotNull @Valid Definition definition,@Min(0) @Max(10000) int expectedRevision,@NotBlank @Size(max=500) String reason){}
    public record Template(String id,int revision,Definition definition,String reason,Instant createdAt){}
    public record Setting(Event event,String recipient,Definition defaults,Template current){}
    public record Preview(@NotNull @Valid Definition definition,@NotBlank @Size(max=36) String expenseId){}
    public record PreviewResult(String message,boolean enabled,boolean conditionsMatch,boolean wouldNotify,String recipient,String explanation){}
    public record Delivery(String id,String expenseId,String recipientId,String recipientName,Event event,String templateRevisionId,int templateRevision,String outcome,Instant createdAt){}
}
