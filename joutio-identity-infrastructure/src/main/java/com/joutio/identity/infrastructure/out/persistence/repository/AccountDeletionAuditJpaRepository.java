package com.joutio.identity.infrastructure.out.persistence.repository;

import com.joutio.identity.infrastructure.out.persistence.entity.AccountDeletionAuditJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountDeletionAuditJpaRepository extends JpaRepository<AccountDeletionAuditJpaEntity, String> {
}
