package com.joutio.identity.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Ce qui fait le statut public d'un compte ({@code UserStatusAggregate}), envoyé par {@code UserStatusPolicy} depuis
 * les événements du compte. Chaque commande nomme sa source, l'événement du compte et sa séquence
 * ({@code accountVersion}) : une commande déjà appliquée, ou plus ancienne, ne change rien.
 */
public sealed interface UserStatusCommand {

    String statusId();

    static String statusId(String userId) {
        return "status:" + userId;
    }

    /** Inscription : actif, sans Premium. */
    record RecordUserRegistrationCommand(@TargetAggregateIdentifier String statusId, String userId,
                                         long accountVersion, Instant at) implements UserStatusCommand {

        public static RecordUserRegistrationCommand of(String userId, long accountVersion, Instant at) {
            return new RecordUserRegistrationCommand(UserStatusCommand.statusId(userId), userId, accountVersion, at);
        }
    }

    /** Suspension, {@code suspendedUntil} nul : définitive. */
    record RecordUserSuspensionCommand(@TargetAggregateIdentifier String statusId, String userId,
                                       @Nullable Instant suspendedUntil, long accountVersion, Instant at)
            implements UserStatusCommand {

        public static RecordUserSuspensionCommand of(String userId, @Nullable Instant suspendedUntil,
                                                     long accountVersion, Instant at) {
            return new RecordUserSuspensionCommand(UserStatusCommand.statusId(userId), userId, suspendedUntil,
                    accountVersion, at);
        }
    }

    /** Réintégration, manuelle ou par le balayeur des suspensions échues. */
    record RecordUserReinstatementCommand(@TargetAggregateIdentifier String statusId, String userId,
                                          long accountVersion, Instant at) implements UserStatusCommand {

        public static RecordUserReinstatementCommand of(String userId, long accountVersion, Instant at) {
            return new RecordUserReinstatementCommand(UserStatusCommand.statusId(userId), userId, accountVersion, at);
        }
    }

    /** Droit Premium accordé ({@code granted}, échéance {@code premiumUntil}, nulle : sans échéance) ou retiré. */
    record RecordUserPremiumCommand(@TargetAggregateIdentifier String statusId, String userId, boolean granted,
                                    @Nullable Instant premiumUntil, long accountVersion, Instant at)
            implements UserStatusCommand {

        public static RecordUserPremiumCommand of(String userId, boolean granted, @Nullable Instant premiumUntil,
                                                  long accountVersion, Instant at) {
            return new RecordUserPremiumCommand(UserStatusCommand.statusId(userId), userId, granted, premiumUntil,
                    accountVersion, at);
        }
    }

    /** Suppression du compte : le statut disparaît, puis son agrégat est effacé de l'event store. */
    record DeleteUserStatusCommand(@TargetAggregateIdentifier String statusId, String userId, Instant at)
            implements UserStatusCommand {

        public static DeleteUserStatusCommand of(String userId, Instant at) {
            return new DeleteUserStatusCommand(UserStatusCommand.statusId(userId), userId, at);
        }
    }
}
