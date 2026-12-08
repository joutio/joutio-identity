package com.joutio.identity.domain.event;

import com.joutio.identity.domain.model.UserStatus;

import java.time.Instant;

/** Le statut public d'un compte ({@code UserStatusAggregate}). */
public sealed interface UserStatusEvent {

    String userId();

    /**
     * Le statut change : l'état entier après le changement, à la version de l'événement.
     *
     * @param accountVersion séquence de l'événement du compte qui l'a changé (la source de la commande)
     */
    record UserStatusChangedEvent(
            String userId,
            UserStatus userStatus,
            long accountVersion,
            Instant changedAt
    ) implements UserStatusEvent {
    }

    /** Le compte est supprimé : le statut n'existe plus, la ressource sort de l'écran. */
    record UserStatusDeletedEvent(
            String userId,
            Instant deletedAt
    ) implements UserStatusEvent {
    }
}
