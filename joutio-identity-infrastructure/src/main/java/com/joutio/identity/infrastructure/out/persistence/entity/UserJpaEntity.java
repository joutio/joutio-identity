package com.joutio.identity.infrastructure.out.persistence.entity;

import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.microservice.core.domain.model.search.FieldType;
import com.joutio.microservice.core.domain.model.search.Searchable;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * Un compte servi ({@code User}), l'historique de ses suspensions et de ses droits Premium, et ses compteurs de
 * signalements, que lit le catalogue de la console ({@code @Searchable}).
 */
@Getter
@Setter
@Entity
@Table(name = "user_entry")
public class UserJpaEntity {

    @Id
    @Searchable(type = FieldType.STRING)
    @Column(name = "user_id")
    private String userId;

    @Searchable(type = FieldType.STRING)
    @Column(name = "email", nullable = false)
    private String email;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_social_providers_entry", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "provider")
    private Set<SocialProvider> linkedSocialAccounts = new HashSet<>();

    @Searchable(type = FieldType.DATE)
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** {@code AccountStatus}, en texte pour la recherche. */
    @Searchable(type = FieldType.STRING)
    @Column(name = "status", nullable = false)
    private String status;

    /** Échéance de la suspension en cours, pour la console et le balayeur. */
    @Column(name = "suspended_until")
    private Instant suspendedUntil;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private Set<UserSuspensionJpaEntity> suspensions = new HashSet<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private Set<UserPremiumJpaEntity> premiums = new HashSet<>();

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Column(name = "terms_version")
    private String termsVersion;

    @Column(name = "terms_accepted_at")
    private Instant termsAcceptedAt;

    @Column(name = "staff", nullable = false)
    private boolean staff;

    @Column(name = "version", nullable = false)
    private long version;

    @Searchable(type = FieldType.NUMBER)
    @Column(name = "open_reports", nullable = false)
    private int openReports;

    @Searchable(type = FieldType.NUMBER)
    @Column(name = "total_reports", nullable = false)
    private int totalReports;

    @Searchable(type = FieldType.DATE)
    @Column(name = "last_reported_at")
    private Instant lastReportedAt;
}
