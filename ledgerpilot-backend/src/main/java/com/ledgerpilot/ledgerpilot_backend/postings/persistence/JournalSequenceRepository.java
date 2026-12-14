package com.ledgerpilot.ledgerpilot_backend.postings.persistence;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.JournalSequence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface JournalSequenceRepository extends JpaRepository<JournalSequence,String>{Optional<JournalSequence> findByTenantId(String tenant);}
