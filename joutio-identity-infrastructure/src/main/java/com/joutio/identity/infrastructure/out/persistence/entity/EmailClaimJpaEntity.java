package com.joutio.identity.infrastructure.out.persistence.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Réservation d'un email (clé primaire) par un compte. */
@Getter
@Setter
@Entity
@Table(name = "email_claim")
public class EmailClaimJpaEntity {

    @Id
    @Column(name = "email")
    private String email;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
