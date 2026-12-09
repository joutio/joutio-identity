package com.joutio.identity.infrastructure.out.persistence.repository;

import com.joutio.identity.infrastructure.out.persistence.entity.AccountDeletionCodeJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountDeletionCodeJpaRepository extends JpaRepository<AccountDeletionCodeJpaEntity, String> {
}
