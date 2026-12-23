package com.joutio.identity.application.handler.event;

import com.joutio.identity.application.config.StaffBootstrapSettings;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class StaffBootstrapHandlerTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    private static final UserIdentifier USER = new UserIdentifier("user-1");

    private final CommandGateway commands = mock(CommandGateway.class);
    private final StaffBootstrapHandler handler = new StaffBootstrapHandler(
            new StaffBootstrapSettings(Set.of(" Admin@Joutio.dev ")), commands);

    @Test
    void aListedAccount_isNamedByTheSystemAccount() {
        handler.on(new UserEvent.UserRegisteredEvent(USER, new EmailAddress("admin@joutio.dev"), null, NOW));

        verify(commands).send(new UserCommand.GrantStaffCommand(
                USER, new UserIdentifier(JoutioConstants.SYSTEM_USER_ID)));
    }

    @Test
    void anUnlistedAccount_isLeftAlone() {
        handler.on(new UserEvent.UserRegisteredEvent(USER, new EmailAddress("player@joutio.dev"), null, NOW));

        verify(commands, never()).send(any());
    }
}
