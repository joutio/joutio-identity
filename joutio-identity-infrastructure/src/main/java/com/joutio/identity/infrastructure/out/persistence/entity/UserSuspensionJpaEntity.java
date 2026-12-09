package com.joutio.identity.infrastructure.out.persistence.entity;

import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserSuspensionReason;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Une suspension de l'historique d'un compte. */
@Getter
@Setter
@Entity
@Table(name = "user_suspension")
public class UserSuspensionJpaEntity {

    @Id
    @Column(name = "suspension_id")
    private String suspensionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false)
    private UserSuspensionReason reason;

    @Column(name = "note")
    private String note;

    @Column(name = "suspended_by", nullable = false)
    private String suspendedBy;

    @Column(name = "suspended_at", nullable = false)
    private Instant suspendedAt;

    @Column(name = "suspended_until")
    private Instant suspendedUntil;

    @Column(name = "reinstated_at")
    private Instant reinstatedAt;

    @Column(name = "reinstated_by")
    private String reinstatedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "reinstatement_reason")
    private SuspensionReinstatementReason reinstatementReason;

    @Column(name = "reinstatement_note")
    private String reinstatementNote;
}
