package com.ledgerpilot.ledgerpilot_backend.identity.persistence;

import com.ledgerpilot.ledgerpilot_backend.identity.domain.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<UserAccount, String> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from UserAccount u where u.id=:id")
    Optional<UserAccount> lockForSecurity(@org.springframework.data.repository.query.Param("id") String id);
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from UserAccount u where lower(u.email)=lower(:email)")
    Optional<UserAccount> lockByEmail(@org.springframework.data.repository.query.Param("email") String email);

    boolean existsByEmailIgnoreCase(String email);
}
