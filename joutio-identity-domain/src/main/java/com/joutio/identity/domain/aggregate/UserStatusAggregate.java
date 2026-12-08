package com.joutio.identity.domain.aggregate;

import com.joutio.identity.domain.command.UserStatusCommand;
import com.joutio.identity.domain.event.UserStatusEvent;
import com.joutio.identity.domain.model.UserStatus;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateCreationPolicy;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.modelling.command.CreationPolicy;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.util.function.UnaryOperator;

/**
 * Le statut public d'un compte ({@code status:<userId>}) : suspendu ou non, Premium ou non. Séparé du compte, qui
 * porte des données privées, pour être lu par tous. Nourri par {@code UserStatusPolicy} : chaque commande nomme
 * l'événement du compte qui l'a produite ({@code accountVersion}), si bien qu'une commande rejouée ou en retard ne
 * change rien. Supprimé avec le compte.
 */
@Aggregate
public class UserStatusAggregate {

    @AggregateIdentifier
    private String statusId;
    private UserStatus status;
    /** Séquence du dernier événement du compte appliqué. */
    private long accountVersion = -1;

    protected UserStatusAggregate() {
    }

    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public void handle(UserStatusCommand.RecordUserRegistrationCommand command) {
        change(command.userId(), command.accountVersion(), command.at(), current -> current);
    }

    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public void handle(UserStatusCommand.RecordUserSuspensionCommand command) {
        change(command.userId(), command.accountVersion(), command.at(),
                current -> current.suspended(command.suspendedUntil()));
    }

    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public void handle(UserStatusCommand.RecordUserReinstatementCommand command) {
        change(command.userId(), command.accountVersion(), command.at(), UserStatus::reinstated);
    }

    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public void handle(UserStatusCommand.RecordUserPremiumCommand command) {
        change(command.userId(), command.accountVersion(), command.at(),
                current -> current.withPremium(command.granted(), command.premiumUntil()));
    }

    /** Idempotente : un statut déjà supprimé est refusé par Axon ({@code AggregateDeletedException}), sans effet. */
    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public void handle(UserStatusCommand.DeleteUserStatusCommand command) {
        AggregateLifecycle.apply(new UserStatusEvent.UserStatusDeletedEvent(command.userId(), command.at()));
    }

    @EventSourcingHandler
    void on(UserStatusEvent.UserStatusChangedEvent event) {
        this.statusId = UserStatusCommand.statusId(event.userId());
        this.status = event.userStatus();
        this.accountVersion = event.accountVersion();
    }

    @EventSourcingHandler
    void on(UserStatusEvent.UserStatusDeletedEvent event) {
        this.statusId = UserStatusCommand.statusId(event.userId());
        AggregateLifecycle.markDeleted();
    }

    /**
     * Applique {@code change} au statut courant (celui d'une inscription s'il n'existe pas encore) ; rien si la source
     * est déjà appliquée ou si l'état ne change pas.
     */
    private void change(String userId, long sourceVersion, Instant at, UnaryOperator<UserStatus> change) {
        if (sourceVersion <= accountVersion) {
            return;
        }
        UserStatus current = status == null ? UserStatus.registered(userId) : status;
        UserStatus next = change.apply(current);
        if (status != null && next.equals(status)) {
            return;
        }
        AggregateLifecycle.apply(new UserStatusEvent.UserStatusChangedEvent(userId, next.at(nextVersion()),
                sourceVersion, at));
    }

    /** Séquence du prochain événement : la version qu'il porte. */
    private static long nextVersion() {
        Long current = AggregateLifecycle.getVersion();
        return current == null ? 0 : current + 1;
    }
}
