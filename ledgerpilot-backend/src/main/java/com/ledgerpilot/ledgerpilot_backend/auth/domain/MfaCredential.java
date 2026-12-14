package com.ledgerpilot.ledgerpilot_backend.auth.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="mfa_credentials") @Getter @Setter @NoArgsConstructor
public class MfaCredential {
    @Id @Column(length=36,columnDefinition="char(36)") private String userId;
    @Column(nullable=false,length=256) private String encryptedSecret;
    @Column(nullable=false) private boolean enabled;
    @Column(nullable=false) private Instant enrollmentExpiresAt;
    @Column(nullable=false) private long lastUsedStep = -1;
    @Column(nullable=false,length=2000) private String recoveryHashes = "";
    @Version private long version;
    public MfaCredential(String userId,String secret){this.userId=userId;encryptedSecret=secret;enrollmentExpiresAt=Instant.now().plusSeconds(600);}
}
