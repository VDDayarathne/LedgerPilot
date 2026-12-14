package com.ledgerpilot.ledgerpilot_backend.postings.persistence;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.JournalOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
public interface JournalOutboxRepository extends JpaRepository<JournalOutbox,String>{long countByTenantIdAndJournalId(String tenant,String journal);}
