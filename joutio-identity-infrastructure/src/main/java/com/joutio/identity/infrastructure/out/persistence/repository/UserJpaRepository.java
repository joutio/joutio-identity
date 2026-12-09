package com.joutio.identity.infrastructure.out.persistence.repository;

import com.joutio.identity.infrastructure.out.persistence.entity.UserJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserJpaRepository extends JpaRepository<UserJpaEntity, String>, JpaSpecificationExecutor<UserJpaEntity> {

    Optional<UserJpaEntity> findFirstByEmailIgnoreCaseAndStatusNot(String email, String status);

    List<UserJpaEntity> findTop100ByStatusAndSuspendedUntilLessThanEqualOrderBySuspendedUntilAsc(String status,
                                                                                               Instant now);

    long countByStatus(String status);

    long countByOpenReportsGreaterThan(int openReports);
}
