package com.ledgerpilot.ledgerpilot_backend.expenses.application;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseContracts.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.WorkflowContracts.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.PolicyRepository;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.ApproverDirectory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Single planner for advisory previews and authoritative tenant-locked submission. */
@Service
public class ApprovalRouting {
    private record Candidate(String id,int revision,PolicySpec spec) {}
    private final PolicyRepository policies;private final ApproverDirectory directory;private final ExpenseFieldRules rules;private final ObjectMapper json;
    public ApprovalRouting(PolicyRepository p,ApproverDirectory d,ExpenseFieldRules r,ObjectMapper j){policies=p;directory=d;rules=r;json=j;}
    public Preview plan(String tenant,Context c,PolicySpec candidate,String replacedFamily){
        LocalDate today=LocalDate.now(ZoneOffset.UTC);var facts=new FormContracts.Context(c.categoryId(),c.departmentId(),c.currency(),c.total());
        var all=new ArrayList<Candidate>();for(var p:policies.findAllByTenantIdAndActiveTrueOrderByPriorityAsc(tenant))if(!Objects.equals(p.getFamilyId(),replacedFamily))all.add(new Candidate(p.getId(),p.getRevision(),json.readValue(p.getDefinitionJson(),PolicySpec.class)));
        if(candidate!=null)all.add(new Candidate("candidate",0,candidate));all.sort(Comparator.comparingInt((Candidate p)->p.spec().priority()).thenComparing(Candidate::id));
        var matches=new ArrayList<Match>();var eligible=new ArrayList<Candidate>();
        for(var p:all){var s=p.spec();var reasons=new ArrayList<String>();
            if(!s.currency().equals(c.currency()))reasons.add("Currency does not match.");
            if(new BigDecimal(c.total()).compareTo(new BigDecimal(s.minimum()))<0)reasons.add("Total is below the inclusive minimum.");
            if(s.maximum()!=null&&new BigDecimal(c.total()).compareTo(new BigDecimal(s.maximum()))>=0)reasons.add("Total reaches/exceeds the exclusive maximum.");
            if(s.categoryId()!=null&&!s.categoryId().equals(c.categoryId()))reasons.add("Category does not match.");
            if(s.departmentId()!=null&&!s.departmentId().equals(c.departmentId()))reasons.add("Department does not match.");
            if(s.validFrom()!=null&&today.isBefore(s.validFrom())||s.validUntil()!=null&&today.isAfter(s.validUntil()))reasons.add("Outside the UTC submission-date window.");
            if(!rules.matchesConditions(s.conditions(),facts))reasons.add("Additional AND/OR routing conditions did not match.");
            boolean matched=reasons.isEmpty();matches.add(new Match(p.id(),p.revision(),s.name(),s.priority(),matched,matched?List.of("All routing conditions match."):reasons));if(matched)eligible.add(p);
        }
        if(eligible.isEmpty())return new Preview(false,"APPROVAL_POLICY_MISSING","No active approval policy matches this expense.",null,null,null,null,matches,List.of(),today,c.submitterId());
        if(eligible.size()>1&&eligible.get(0).spec().priority()==eligible.get(1).spec().priority())return new Preview(false,"APPROVAL_POLICY_AMBIGUOUS","Matching policies share the lowest priority. Resolve the tie before submission.",null,null,null,null,matches,List.of(),today,c.submitterId());
        var selected=eligible.getFirst();var spec=selected.spec();var stages=new ArrayList<Stage>();var execution=new ArrayList<StageSpec>();boolean ready=true;
        for(int index=0;index<spec.stages().size();index++){var stage=spec.stages().get(index);boolean include=rules.matchesConditions(stage.conditions(),facts);
            var people=include?directory.eligible(tenant,stage.role(),stage.userIds()).stream().filter(p->!p.userId().equals(c.submitterId())).sorted(Comparator.comparing(ApproverDirectory.Person::userId)).toList():List.<ApproverDirectory.Person>of();
            int votes=stage.voting().equals("ALL")?people.size():stage.voting().equals("ANY")?1:stage.requiredVotes();
            boolean quorum=!include||votes>0&&people.size()>=votes;if(!quorum)ready=false;
            if(include)execution.add(new StageSpec(stage.name(),stage.role(),stage.userIds(),Math.max(1,votes),stage.conditions(),stage.voting()));
            stages.add(new Stage(index+1,include?execution.size():null,stage.name(),include,stage.voting(),votes,people,!include?"Skipped: stage conditions did not match.":quorum?"Included; submitter excluded; quorum available.":"Blocked: not enough active approvers after excluding the submitter."));
        }
        if(execution.isEmpty())return new Preview(false,"APPROVAL_EMPTY_ROUTE","No approval stages remain. Automatic approval is not allowed.",selected.id(),selected.revision(),spec,null,matches,stages,today,c.submitterId());
        var resolved=new PolicySpec(spec.name(),spec.priority(),spec.currency(),spec.minimum(),spec.maximum(),spec.categoryId(),spec.departmentId(),spec.validFrom(),spec.validUntil(),spec.allowDelegation(),spec.reminderHours(),spec.maxReminders(),List.copyOf(execution),spec.conditions());
        return new Preview(ready,ready?"READY":"APPROVAL_QUORUM_UNAVAILABLE",ready?"Route ready. Submission rechecks current policies and memberships.":"A selected stage lacks enough active approvers after excluding the submitter.",selected.id(),selected.revision(),spec,resolved,matches,stages,today,c.submitterId());
    }
}
