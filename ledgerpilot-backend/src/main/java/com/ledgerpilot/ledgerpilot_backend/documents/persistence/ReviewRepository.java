package com.ledgerpilot.ledgerpilot_backend.documents.persistence;
import com.ledgerpilot.ledgerpilot_backend.documents.domain.DocumentReview;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ReviewRepository extends JpaRepository<DocumentReview,String> {
    List<DocumentReview> findAllByTenantIdAndDocumentIdOrderByCreatedAtDesc(String tenant, String document);
}
