package com.joutio.identity.domain.event;

import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

/** Les faits du compte d'un joueur ({@code UserAggregate}). */
public sealed interface UserEvent extends DomainEvent {

    UserIdentifier userId();

    /**
     * Inscription. {@code provider} est non nul uniquement pour un enregistrement social. Le compte ne porte aucun mot
     * de passe : l'authentification repose sur un code à usage unique (OTP email) ou sur un provider social.
     */
    record UserRegisteredEvent(
            UserIdentifier userId,
            EmailAddress email,
            @Nullable SocialProvider provider,
            Instant createdAt
    ) implements UserEvent {
    }

    /** Un compte existant lie un nouveau provider social. */
    record SocialProviderLinkedEvent(
            UserIdentifier userId,
            SocialProvider provider,
            Instant linkedAt
    ) implements UserEvent {
    }

    /**
     * Suspension. L'email est porté pour que les consommateurs (email, notification) soient autosuffisants.
     * {@code suspendedUntil} nul = suspension définitive.
     */
    record UserSuspendedEvent(
            UserIdentifier userId,
            EmailAddress email,
            UserSuspensionIdentifier suspensionId,
            UserSuspensionReason reason,
            @Nullable ModerationNote note,
            UserIdentifier suspendedBy,
            Instant suspendedAt,
            @Nullable Instant suspendedUntil
    ) implements UserEvent {
    }

    /** Réintégration d'un compte suspendu (manuelle ou par expiration). */
    record UserReinstatedEvent(
            UserIdentifier userId,
            EmailAddress email,
            UserSuspensionIdentifier suspensionId,
            SuspensionReinstatementReason reason,
            @Nullable ModerationNote note,
            UserIdentifier reinstatedBy,
            Instant reinstatedAt
    ) implements UserEvent {
    }

    /** Droit Premium accordé ou remplacé (prolongation, nouvelle échéance). {@code premiumUntil} nul = sans échéance. */
    record UserPremiumGrantedEvent(
            UserIdentifier userId,
            UserPremiumIdentifier premiumId,
            PremiumSource source,
            @Nullable Instant premiumUntil,
            UserIdentifier grantedBy,
            Instant grantedAt
    ) implements UserEvent {
    }

    /** Droit Premium retiré avant son échéance. */
    record UserPremiumRevokedEvent(
            UserIdentifier userId,
            UserPremiumIdentifier premiumId,
            @Nullable ModerationNote note,
            UserIdentifier revokedBy,
            Instant revokedAt
    ) implements UserEvent {
    }

    /** Droit Premium arrivé à son échéance ({@code expiredAt} = son {@code premiumUntil}), sans avoir été retiré. */
    record UserPremiumExpiredEvent(
            UserIdentifier userId,
            UserPremiumIdentifier premiumId,
            Instant expiredAt
    ) implements UserEvent {
    }

    /** Le compte est nommé administrateur de Joutio ; le compte système l'est dès son inscription. */
    record UserStaffGrantedEvent(
            UserIdentifier userId,
            UserIdentifier grantedBy,
            Instant grantedAt
    ) implements UserEvent {
    }

    /** Le compte n'est plus administrateur de Joutio. */
    record UserStaffRevokedEvent(
            UserIdentifier userId,
            UserIdentifier revokedBy,
            Instant revokedAt
    ) implements UserEvent {
    }

    /** Date de naissance renseignée ou corrigée. Donnée privée : aucun service hors d'identity ne la projette. */
    record UserBirthDateUpdatedEvent(
            UserIdentifier userId,
            LocalDate birthDate,
            UserIdentifier updatedBy,
            Instant updatedAt
    ) implements UserEvent {
    }

    /** Le joueur a accepté la version {@code version} des CGU. */
    record UserTermsAcceptedEvent(
            UserIdentifier userId,
            TermsVersion version,
            Instant acceptedAt
    ) implements UserEvent {
    }

    /** Suppression définitive, transverse : chaque service efface les données du joueur. */
    record UserAccountDeletedEvent(
            UserIdentifier userId,
            AccountDeletionIdentifier deletionId,
            Instant deletedAt
    ) implements UserEvent {
    }
}
