package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Événements de lecture du compte vu par son joueur (ressource {@code account}) : la part du joueur de chaque fait du
 * compte ({@link #of(UserEvent)}), sans note interne ni auteur. Émis par {@code UserProjection} en
 * {@code EventEnvelope}, à la séquence du fait.
 */
public sealed interface UserAccountEvent {

    UserIdentifier userId();

    static UserAccountEvent of(UserEvent event) {
        return switch (event) {
            case UserEvent.UserRegisteredEvent registered -> new UserAccountRegisteredEvent(registered.userId(),
                    registered.email(), registered.provider(), registered.createdAt());
            case UserEvent.SocialProviderLinkedEvent linked ->
                    new UserAccountProviderLinkedEvent(linked.userId(), linked.provider());
            case UserEvent.UserSuspendedEvent suspended -> new UserAccountSuspendedEvent(suspended.userId(),
                    suspended.suspensionId(), suspended.reason(), suspended.suspendedAt(), suspended.suspendedUntil());
            case UserEvent.UserReinstatedEvent reinstated -> new UserAccountReinstatedEvent(reinstated.userId());
            case UserEvent.UserPremiumGrantedEvent granted -> new UserAccountPremiumGrantedEvent(granted.userId(),
                    granted.premiumId(), granted.source(), granted.premiumUntil(), granted.grantedAt());
            case UserEvent.UserPremiumRevokedEvent revoked -> new UserAccountPremiumRevokedEvent(revoked.userId());
            case UserEvent.UserBirthDateUpdatedEvent updated ->
                    new UserAccountBirthDateUpdatedEvent(updated.userId(), updated.birthDate());
            case UserEvent.UserTermsAcceptedEvent accepted ->
                    new UserAccountTermsAcceptedEvent(accepted.userId(), accepted.version(), accepted.acceptedAt());
            case UserEvent.UserAccountDeletedEvent deleted -> new UserAccountDeletedEvent(deleted.userId());
        };
    }

    /** {@code provider} nul : inscription par code. */
    record UserAccountRegisteredEvent(UserIdentifier userId, EmailAddress email, @Nullable SocialProvider provider,
                                      Instant createdAt) implements UserAccountEvent {
    }

    record UserAccountProviderLinkedEvent(UserIdentifier userId, SocialProvider provider) implements UserAccountEvent {
    }

    /** {@code suspendedUntil} nul : suspension définitive. */
    record UserAccountSuspendedEvent(UserIdentifier userId, UserSuspensionIdentifier suspensionId,
                                     UserSuspensionReason reason, Instant suspendedAt,
                                     @Nullable Instant suspendedUntil) implements UserAccountEvent {
    }

    record UserAccountReinstatedEvent(UserIdentifier userId) implements UserAccountEvent {
    }

    /** {@code premiumUntil} nul : sans échéance. */
    record UserAccountPremiumGrantedEvent(UserIdentifier userId, UserPremiumIdentifier premiumId, PremiumSource source,
                                          @Nullable Instant premiumUntil, Instant grantedAt)
            implements UserAccountEvent {
    }

    record UserAccountPremiumRevokedEvent(UserIdentifier userId) implements UserAccountEvent {
    }

    record UserAccountBirthDateUpdatedEvent(UserIdentifier userId, LocalDate birthDate) implements UserAccountEvent {
    }

    record UserAccountTermsAcceptedEvent(UserIdentifier userId, TermsVersion version, Instant acceptedAt)
            implements UserAccountEvent {
    }

    /** Le compte est supprimé : il reste servi, anonymisé, au statut {@code DELETED}. */
    record UserAccountDeletedEvent(UserIdentifier userId) implements UserAccountEvent {
    }
}
