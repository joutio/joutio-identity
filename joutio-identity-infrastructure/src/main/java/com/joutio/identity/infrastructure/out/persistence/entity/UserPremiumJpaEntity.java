package com.joutio.identity.infrastructure.out.persistence.entity;

import com.joutio.identity.domain.model.PremiumSource;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Un droit Premium de l'historique d'un compte. */
@Getter
@Setter
@Entity
@Table(name = "user_premium")
public class UserPremiumJpaEntity {

    @Id
    @Column(name = "premium_id")
    private String premiumId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false)
    private PremiumSource source;

    @Column(name = "premium_until")
    private Instant premiumUntil;

    @Column(name = "granted_by", nullable = false)
    private String grantedBy;

    @Column(name = "granted_at", nullable = false)
    private Instant grantedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoked_by")
    private String revokedBy;

    @Column(name = "revocation_note")
    private String revocationNote;
}
