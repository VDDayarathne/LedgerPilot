package com.ledgerpilot.ledgerpilot_backend.postings.persistence;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.NumberingRevision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.util.Optional;
public interface NumberingRevisionRepository extends JpaRepository<NumberingRevision,String> {
    Optional<NumberingRevision> findFirstByTenantIdOrderByRevisionDesc(String tenant);
    Page<NumberingRevision> findByTenantIdOrderByRevisionDesc(String tenant,Pageable page);
}
