package com.joutio.identity.infrastructure.out.persistence.repository;

import com.joutio.identity.infrastructure.out.persistence.entity.LoginCodeJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface LoginCodeJpaRepository extends JpaRepository<LoginCodeJpaEntity, String> {

    void deleteByEmailAndCreatedAtBefore(String email, Instant cutoff);
}
