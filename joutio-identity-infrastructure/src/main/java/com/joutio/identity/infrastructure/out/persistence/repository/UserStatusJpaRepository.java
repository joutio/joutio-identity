package com.joutio.identity.infrastructure.out.persistence.repository;

import com.joutio.identity.infrastructure.out.persistence.entity.UserStatusEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserStatusJpaRepository extends JpaRepository<UserStatusEntity, String> {
}
