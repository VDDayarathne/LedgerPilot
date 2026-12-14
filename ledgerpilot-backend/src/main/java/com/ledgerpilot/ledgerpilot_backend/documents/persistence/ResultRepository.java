package com.ledgerpilot.ledgerpilot_backend.documents.persistence;
import com.ledgerpilot.ledgerpilot_backend.documents.domain.ExtractionResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ResultRepository extends JpaRepository<ExtractionResult,String> {
    List<ExtractionResult> findAllByTenantIdAndDocumentIdOrderByAttemptDesc(String tenant, String document);
    Optional<ExtractionResult> findFirstByTenantIdAndDocumentIdOrderByAttemptDesc(String tenant, String document);
}
