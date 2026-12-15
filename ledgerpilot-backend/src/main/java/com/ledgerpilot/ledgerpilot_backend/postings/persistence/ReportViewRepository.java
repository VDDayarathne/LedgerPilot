package com.ledgerpilot.ledgerpilot_backend.postings.persistence;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.ReportView;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ReportViewRepository extends JpaRepository<ReportView,String> {
    List<ReportView> findByTenantIdAndOwnerIdOrderByCreatedAtAscIdAsc(String tenant,String owner);
    Optional<ReportView> findByTenantIdAndOwnerIdAndId(String tenant,String owner,String id);
}
