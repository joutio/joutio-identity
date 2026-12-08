package com.joutio.identity.domain.event;

import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Le compte d'un joueur ({@code UserAggregate}) : chaque événement porte, dans {@link #user()}, le compte entier après le
 * changement, à la version de l'événement (séquence de l'agrégat). C'est le record que sert {@code GetUserQuery} et
 * qu'applique le client. Les autres champs restent pour les consommateurs des autres services.
 *
 * <p>Les événements écrits avant la migration V2 n'ont pas de {@code user} ({@code null}) : l'agrégat les rejoue champ
 * par champ, la projection les ignore.</p>
 */
public sealed interface UserEvent {

    String userId();

    /** Le compte entier après le changement, à la version de cet événement. */
    User user();

    /**
     * Inscription. {@code provider} est non nul uniquement pour un enregistrement social. Le compte ne porte aucun mot
     * de passe : l'authentification repose sur un code à usage unique (OTP email) ou sur un provider social.
     */
    record UserRegisteredEvent(
            String userId,
            String email,
            @Nullable SocialProvider provider,
            Instant createdAt,
            User user
    ) implements UserEvent {
    }

    /** Un compte existant lie un nouveau provider social. */
    record SocialProviderLinkedEvent(
            String userId,
            SocialProvider provider,
            Instant linkedAt,
            User user
    ) implements UserEvent {
    }

    /**
     * Connexion réussie (OTP ou sociale), y compris la première qui suit la création du compte. Le compte ne change
     * pas : seule sa version avance.
     */
    record UserLoggedInEvent(
            String userId,
            Instant loggedInAt,
            User user
    ) implements UserEvent {
    }

    /**
     * Suspension. L'email est porté pour que les consommateurs (email, notification) soient autosuffisants.
     * {@code suspendedUntil} nul = suspension définitive.
     */
    record UserSuspendedEvent(
            String userId,
            String email,
            String suspensionId,
            UserSuspensionReason reason,
            @Nullable String note,
            String suspendedBy,
            Instant suspendedAt,
            @Nullable Instant suspendedUntil,
            User user
    ) implements UserEvent {
    }

    /**
     * Suppression définitive, transverse : chaque service efface les données du joueur. Le compte porté est anonymisé
     * (statut {@code DELETED}, e-mail {@code deleted-<userId>@invalid.local}, aucune donnée personnelle).
     */
    record UserAccountDeletedEvent(
            String userId,
            String deletionId,
            Instant deletedAt,
            User user
    ) implements UserEvent {
    }

    /** Réintégration d'un compte suspendu (manuelle ou par expiration). */
    record UserReinstatedEvent(
            String userId,
            String email,
            @Nullable String suspensionId,
            SuspensionReinstatementReason reason,
            @Nullable String note,
            String reinstatedBy,
            Instant reinstatedAt,
            User user
    ) implements UserEvent {
    }

    /** Droit Premium accordé ou remplacé (prolongation, nouvelle échéance). {@code premiumUntil} nul = sans échéance. */
    record UserPremiumGrantedEvent(
            String userId,
            PremiumSource source,
            @Nullable Instant premiumUntil,
            String grantedBy,
            Instant grantedAt,
            User user
    ) implements UserEvent {
    }

    /** Droit Premium retiré avant son échéance. */
    record UserPremiumRevokedEvent(
            String userId,
            PremiumSource source,
            @Nullable String note,
            String revokedBy,
            Instant revokedAt,
            User user
    ) implements UserEvent {
    }

    /** Date de naissance renseignée ou corrigée. Donnée privée : aucun service hors d'identity ne la projette. */
    record UserBirthDateSetEvent(
            String userId,
            LocalDate birthDate,
            String setBy,
            Instant setAt,
            User user
    ) implements UserEvent {
    }

    /** Le joueur a accepté la version {@code version} des CGU (2026-11-15). */
    record UserTermsAcceptedEvent(
            String userId,
            String version,
            Instant acceptedAt,
            User user
    ) implements UserEvent {
    }
}
