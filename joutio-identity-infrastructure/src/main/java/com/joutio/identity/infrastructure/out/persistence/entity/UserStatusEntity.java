package com.joutio.identity.infrastructure.out.persistence.entity;

import com.joutio.identity.domain.model.AccountStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Read model du statut public d'un compte ({@code UserStatus}). */
@Getter
@Setter
@Entity
@Table(name = "user_status")
public class UserStatusEntity {

    @Id
    @Column(name = "user_id", length = 255, nullable = false)
    private String userId;

    @Column(name = "status", length = 20, nullable = false)
    @Enumerated(EnumType.STRING)
    private AccountStatus status;

    @Column(name = "suspended_until")
    private Instant suspendedUntil;

    @Column(name = "premium", nullable = false)
    private boolean premium;

    @Column(name = "premium_until")
    private Instant premiumUntil;

    @Column(name = "version", nullable = false)
    private long version;
}
