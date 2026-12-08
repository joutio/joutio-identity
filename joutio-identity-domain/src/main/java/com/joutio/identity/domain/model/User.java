package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

/**
 * Le compte d'un joueur, état de {@code UserAggregate} : porté entier par chacun de ses événements, stocké tel quel par
 * la projection et servi tel quel ({@code GetUserQuery}, ressource {@code account}, lue par le joueur seul, et filtre
 * d'accès du BFF). Un compte supprimé reste stocké, anonymisé, au statut {@link AccountStatus#DELETED}.
 *
 * <p>Aucun mot de passe : l'authentification est passwordless (OTP email) ou sociale. Les règles qui dépendent de
 * l'heure ou de la configuration (suspension échue, Premium effectif, CGU en vigueur, date de naissance exigée) se
 * jugent à la lecture.</p>
 *
 * @param suspension      dernière suspension connue, gardée après la réintégration ; le statut fait foi
 * @param premium         droit Premium accordé, {@code null} sans droit (un droit échu reste stocké)
 * @param birthDate       privée, {@code null} tant qu'elle n'est pas renseignée
 * @param termsVersion    version des CGU acceptée (2026-11-15), {@code null} : jamais acceptées explicitement
 * @param termsAcceptedAt date de cette acceptation
 * @param version         séquence de l'événement qui porte cet état
 */
public record User(
        String userId,
        String email,
        Set<SocialProvider> linkedSocialAccounts,
        Instant createdAt,
        AccountStatus status,
        @Nullable UserSuspension suspension,
        @Nullable UserPremium premium,
        @Nullable LocalDate birthDate,
        @Nullable String termsVersion,
        @Nullable Instant termsAcceptedAt,
        long version
) {

    public User {
        status = status == null ? AccountStatus.ACTIVE : status;
        linkedSocialAccounts = linkedSocialAccounts == null ? Set.of() : Set.copyOf(linkedSocialAccounts);
    }

    /** Un compte qui vient de s'inscrire, actif, premier événement. */
    public User(String userId, String email, Set<SocialProvider> linkedSocialAccounts, Instant createdAt) {
        this(userId, email, linkedSocialAccounts, createdAt, AccountStatus.ACTIVE, null, null, null, null, null, 0);
    }

    /** Constructeur de test : compte sans date de naissance ni CGU. */
    public User(String userId,
                String email,
                Set<SocialProvider> linkedSocialAccounts,
                Instant createdAt,
                AccountStatus status,
                UserSuspension suspension,
                UserPremium premium) {
        this(userId, email, linkedSocialAccounts, createdAt, status, suspension, premium, null, null, null, 0);
    }

    /** Le même compte, à {@code nextVersion}. */
    public User withVersion(long nextVersion) {
        return new User(userId, email, linkedSocialAccounts, createdAt, status, suspension, premium, birthDate,
                termsVersion, termsAcceptedAt, nextVersion);
    }

    public User withLinkedSocialAccounts(Set<SocialProvider> accounts) {
        return new User(userId, email, accounts, createdAt, status, suspension, premium, birthDate, termsVersion,
                termsAcceptedAt, version);
    }

    public User withStatus(AccountStatus nextStatus, UserSuspension nextSuspension) {
        return new User(userId, email, linkedSocialAccounts, createdAt, nextStatus, nextSuspension, premium, birthDate,
                termsVersion, termsAcceptedAt, version);
    }

    public User withPremium(UserPremium nextPremium) {
        return new User(userId, email, linkedSocialAccounts, createdAt, status, suspension, nextPremium, birthDate,
                termsVersion, termsAcceptedAt, version);
    }

    public User withBirthDate(LocalDate nextBirthDate) {
        return new User(userId, email, linkedSocialAccounts, createdAt, status, suspension, premium, nextBirthDate,
                termsVersion, termsAcceptedAt, version);
    }

    public User withTermsAccepted(String acceptedVersion, Instant acceptedAt) {
        return new User(userId, email, linkedSocialAccounts, createdAt, status, suspension, premium, birthDate,
                acceptedVersion, acceptedAt, version);
    }

    /** Le compte supprimé : anonymisé, sans provider, suspension, droit, date de naissance ni CGU. */
    public User deleted() {
        return new User(userId, deletedEmail(userId), Set.of(), createdAt, AccountStatus.DELETED, null, null, null,
                null, null, version);
    }

    /** E-mail d'un compte supprimé, qui libère l'adresse réelle. */
    public static String deletedEmail(String userId) {
        return "deleted-" + userId + "@invalid.local";
    }

    /** Droit Premium effectif : accordé, non échu, compte ni suspendu ni supprimé. */
    public boolean premiumActive(Instant now) {
        return PremiumRules.isEffective(status, suspension == null ? null : suspension.suspendedUntil(), premium, now);
    }

    /** Suspension effective : une suspension temporaire échue ne compte plus. */
    public boolean suspended(Instant now) {
        return AccountStatusRules.isSuspended(status, suspension == null ? null : suspension.suspendedUntil(), now);
    }
}
