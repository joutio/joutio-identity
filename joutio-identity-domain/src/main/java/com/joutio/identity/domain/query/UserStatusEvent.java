package com.joutio.identity.domain.query;

import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Optional;

/**
 * Événements de lecture du statut public (ressource {@code user-status}) : la part publique des faits du compte, sans
 * motif ni origine du droit ({@link #of(UserEvent)}). Émis par {@code UserProjection} en {@code EventEnvelope}, à la
 * séquence du fait du compte.
 */
public sealed interface UserStatusEvent {

    UserIdentifier userId();

    /** La part publique de {@code event} ; vide pour un fait privé du compte. */
    static Optional<UserStatusEvent> of(UserEvent event) {
        UserStatusEvent publicEvent = switch (event) {
            case UserEvent.UserRegisteredEvent registered -> new UserStatusCreatedEvent(registered.userId());
            case UserEvent.UserSuspendedEvent suspended ->
                    new UserStatusSuspendedEvent(suspended.userId(), suspended.suspendedUntil());
            case UserEvent.UserReinstatedEvent reinstated -> new UserStatusReinstatedEvent(reinstated.userId());
            case UserEvent.UserPremiumGrantedEvent granted ->
                    new UserStatusPremiumGrantedEvent(granted.userId(), granted.premiumUntil());
            case UserEvent.UserPremiumRevokedEvent revoked -> new UserStatusPremiumRevokedEvent(revoked.userId());
            case UserEvent.UserAccountDeletedEvent deleted -> new UserStatusDeletedEvent(deleted.userId());
            case UserEvent.SocialProviderLinkedEvent ignored -> null;
            case UserEvent.UserBirthDateUpdatedEvent ignored -> null;
            case UserEvent.UserTermsAcceptedEvent ignored -> null;
        };
        return Optional.ofNullable(publicEvent);
    }

    /** Le compte s'inscrit : actif, sans Premium. */
    record UserStatusCreatedEvent(UserIdentifier userId) implements UserStatusEvent {
    }

    /** {@code suspendedUntil} nul : suspension définitive. */
    record UserStatusSuspendedEvent(UserIdentifier userId, @Nullable Instant suspendedUntil)
            implements UserStatusEvent {
    }

    record UserStatusReinstatedEvent(UserIdentifier userId) implements UserStatusEvent {
    }

    /** {@code premiumUntil} nul : sans échéance. */
    record UserStatusPremiumGrantedEvent(UserIdentifier userId, @Nullable Instant premiumUntil)
            implements UserStatusEvent {
    }

    record UserStatusPremiumRevokedEvent(UserIdentifier userId) implements UserStatusEvent {
    }

    /** Le compte est supprimé : le statut n'existe plus. */
    record UserStatusDeletedEvent(UserIdentifier userId) implements UserStatusEvent {
    }
}
