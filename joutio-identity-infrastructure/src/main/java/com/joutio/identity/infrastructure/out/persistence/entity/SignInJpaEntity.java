package com.joutio.identity.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Connexion en cours, le temps de ses actions requises ; {@code pending_actions} : les actions restantes, dans l'ordre, séparées par des virgules. */
@Getter
@Setter
@Entity
@Table(name = "sign_in")
public class SignInJpaEntity {

    @Id
    @Column(name = "sign_in_id")
    private String signInId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "channel", nullable = false)
    private String channel;

    @Column(name = "pending_actions", nullable = false)
    private String pendingActions;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
