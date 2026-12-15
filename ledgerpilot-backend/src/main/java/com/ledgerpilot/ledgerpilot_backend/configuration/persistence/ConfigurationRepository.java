package com.ledgerpilot.ledgerpilot_backend.configuration.persistence;
import com.ledgerpilot.ledgerpilot_backend.configuration.domain.ConfigurationRevision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.time.LocalDate;
import java.util.Optional;

public interface ConfigurationRepository extends JpaRepository<ConfigurationRevision,String> {
    Optional<ConfigurationRevision> findByTenantIdAndId(String tenant,String id);
    Page<ConfigurationRevision> findByTenantIdAndSettingKeyAndScopeAndOwnerKeyOrderByRevisionDesc(String tenant,String key,String scope,String owner,Pageable page);
    Optional<ConfigurationRevision> findFirstByTenantIdAndSettingKeyAndScopeAndOwnerKeyOrderByRevisionDesc(String tenant,String key,String scope,String owner);
    Optional<ConfigurationRevision> findFirstByTenantIdAndSettingKeyAndScopeAndOwnerKeyAndPublishedAtIsNotNullOrderByRevisionDesc(String tenant,String key,String scope,String owner);
    Optional<ConfigurationRevision> findFirstByTenantIdAndSettingKeyAndScopeAndOwnerKeyAndPublishedAtIsNotNullAndEffectiveFromLessThanEqualOrderByRevisionDesc(String tenant,String key,String scope,String owner,LocalDate date);
}
