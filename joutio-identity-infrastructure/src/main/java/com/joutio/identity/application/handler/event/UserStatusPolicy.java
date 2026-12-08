package com.joutio.identity.application.handler.event;

import com.joutio.identity.domain.command.UserStatusCommand.DeleteUserStatusCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserPremiumCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserReinstatementCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserRegistrationCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserSuspensionCommand;
import com.joutio.identity.domain.event.UserEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.DisallowReplay;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.springframework.stereotype.Component;

/**
 * Tient le statut public des comptes ({@code UserStatusAggregate}) : inscription, suspension, réintégration (celle du
 * balayeur comprise), Premium accordé ou retiré, suppression. Sans état : chaque commande reprend les champs de
 * l'événement et nomme sa séquence ({@code accountVersion}) ; l'agrégat
 * n'applique rien deux fois.
 */
@Component
@DisallowReplay
@ProcessingGroup("user-status-policy")
public class UserStatusPolicy {

    private final CommandGateway commands;

    public UserStatusPolicy(CommandGateway commands) {
        this.commands = commands;
    }

    @EventHandler
    public void on(UserEvent.UserRegisteredEvent event, @SequenceNumber long sequence) {
        commands.send(RecordUserRegistrationCommand.of(event.userId(), sequence, event.createdAt()));
    }

    @EventHandler
    public void on(UserEvent.UserSuspendedEvent event, @SequenceNumber long sequence) {
        commands.send(RecordUserSuspensionCommand.of(event.userId(), event.suspendedUntil(), sequence,
                event.suspendedAt()));
    }

    @EventHandler
    public void on(UserEvent.UserReinstatedEvent event, @SequenceNumber long sequence) {
        commands.send(RecordUserReinstatementCommand.of(event.userId(), sequence, event.reinstatedAt()));
    }

    @EventHandler
    public void on(UserEvent.UserPremiumGrantedEvent event, @SequenceNumber long sequence) {
        commands.send(RecordUserPremiumCommand.of(event.userId(), true, event.premiumUntil(), sequence,
                event.grantedAt()));
    }

    @EventHandler
    public void on(UserEvent.UserPremiumRevokedEvent event, @SequenceNumber long sequence) {
        commands.send(RecordUserPremiumCommand.of(event.userId(), false, null, sequence, event.revokedAt()));
    }

    @EventHandler
    public void on(UserEvent.UserAccountDeletedEvent event) {
        commands.send(DeleteUserStatusCommand.of(event.userId(), event.deletedAt()));
    }
}
