package com.ledgerpilot.ledgerpilot_backend.auth.persistence;
import com.ledgerpilot.ledgerpilot_backend.auth.domain.MfaCredential;
import org.springframework.data.jpa.repository.JpaRepository;
public interface MfaCredentialRepository extends JpaRepository<MfaCredential,String> {}
