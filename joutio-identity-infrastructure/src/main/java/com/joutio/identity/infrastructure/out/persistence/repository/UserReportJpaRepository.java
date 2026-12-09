package com.joutio.identity.infrastructure.out.persistence.repository;

import com.joutio.identity.infrastructure.out.persistence.entity.UserReportJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import com.joutio.identity.domain.model.UserReportStatus;

import java.util.List;

public interface UserReportJpaRepository extends JpaRepository<UserReportJpaEntity, String> {

    List<UserReportJpaEntity> findByTargetUserIdOrderByCreatedAtDesc(String targetUserId);

    List<UserReportJpaEntity> findByTargetUserIdOrReporterId(String targetUserId, String reporterId);

    long countByStatus(UserReportStatus status);
}
