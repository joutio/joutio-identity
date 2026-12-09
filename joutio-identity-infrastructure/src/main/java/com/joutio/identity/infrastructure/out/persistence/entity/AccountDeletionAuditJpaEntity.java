package com.joutio.identity.infrastructure.out.persistence.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Audit d'une suppression de compte, sans donnée personnelle. */
@Getter
@Setter
@Entity
@Table(name = "account_deletion_audit")
public class AccountDeletionAuditJpaEntity {

    @Id
    @Column(name = "deletion_id")
    private String deletionId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    /** {@code REQUESTED} puis {@code COMPLETED}. */
    @Column(name = "status", nullable = false)
    private String status;
}
