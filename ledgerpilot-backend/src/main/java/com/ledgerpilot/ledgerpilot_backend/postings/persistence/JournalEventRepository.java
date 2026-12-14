package com.ledgerpilot.ledgerpilot_backend.postings.persistence;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.JournalEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface JournalEventRepository extends JpaRepository<JournalEvent,String>{List<JournalEvent> findAllByTenantIdAndJournalIdOrderByCreatedAtDesc(String tenant,String journal);}
