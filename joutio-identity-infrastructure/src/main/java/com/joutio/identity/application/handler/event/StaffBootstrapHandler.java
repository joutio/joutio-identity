package com.joutio.identity.application.handler.event;

import com.joutio.identity.application.config.StaffBootstrapSettings;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.DisallowReplay;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

/**
 * Amorce le rôle d'administrateur : un compte qui s'inscrit avec une adresse de {@code JOUTIO_ADMIN_EMAILS} est nommé
 * par le compte système. Jamais rejoué : un rejeu nommerait de nouveau un administrateur retiré depuis la console.
 */
@Component
@ProcessingGroup("staff-bootstrap")
public class StaffBootstrapHandler {

    private final StaffBootstrapSettings settings;
    private final CommandGateway commands;

    public StaffBootstrapHandler(StaffBootstrapSettings settings, CommandGateway commands) {
        this.settings = settings;
        this.commands = commands;
    }

    @EventHandler
    @DisallowReplay
    public void on(UserEvent.UserRegisteredEvent event) {
        if (!settings.listed(event.email())) {
            return;
        }
        commands.send(new UserCommand.GrantStaffCommand(
                event.userId(),
                new UserIdentifier(JoutioConstants.SYSTEM_USER_ID)));
    }
}
