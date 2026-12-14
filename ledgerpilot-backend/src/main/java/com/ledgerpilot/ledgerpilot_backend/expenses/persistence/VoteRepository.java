package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ApprovalVote;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface VoteRepository extends JpaRepository<ApprovalVote,String>{
    List<ApprovalVote> findAllByTenantIdAndRunIdOrderByCreatedAtAsc(String tenant,String run);
    boolean existsByTenantIdAndRunIdAndStageAndActorId(String tenant,String run,int stage,String actor);
    long countByTenantIdAndRunIdAndStageAndDecision(String tenant,String run,int stage,String decision);
}
