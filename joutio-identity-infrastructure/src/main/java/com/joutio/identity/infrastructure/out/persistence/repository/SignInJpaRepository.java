package com.joutio.identity.infrastructure.out.persistence.repository;

import com.joutio.identity.infrastructure.out.persistence.entity.SignInJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface SignInJpaRepository extends JpaRepository<SignInJpaEntity, String> {

    void deleteByUserId(String userId);

    void deleteByExpiresAtBefore(Instant now);
}
