package com.joutio.identity.infrastructure.out.persistence.repository;

import com.joutio.identity.infrastructure.out.persistence.entity.EmailClaimJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailClaimJpaRepository extends JpaRepository<EmailClaimJpaEntity, String> {
}
