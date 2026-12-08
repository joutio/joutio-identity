package com.joutio.identity.application.handler.event;

import com.joutio.identity.domain.command.UserStatusCommand.DeleteUserStatusCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserPremiumCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserReinstatementCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserRegistrationCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserSuspensionCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Les commandes reprennent les champs propres aux événements : elles valent aussi pour ceux d'avant la V2. */
class UserStatusPolicyTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant UNTIL = Instant.parse("2026-12-10T10:00:00Z");

    private final CommandGateway commands = mock(CommandGateway.class);
    private final UserStatusPolicy policy = new UserStatusPolicy(commands);

    @Test
    void translatesEachAccountEventIntoAStatusCommandNamingItsSequence() {
        policy.on(new UserEvent.UserRegisteredEvent("u1", "u1@joutio.dev", null, AT, null), 0);
        policy.on(new UserEvent.UserSuspendedEvent("u1", "u1@joutio.dev", "s1", UserSuspensionReason.SPAM, null,
                "admin", AT, UNTIL, null), 1);
        policy.on(new UserEvent.UserReinstatedEvent("u1", "u1@joutio.dev", "s1",
                SuspensionReinstatementReason.EXPIRED, null, "system", AT, null), 2);
        policy.on(new UserEvent.UserPremiumGrantedEvent("u1", PremiumSource.MANUAL, UNTIL, "admin", AT, null), 3);
        policy.on(new UserEvent.UserPremiumRevokedEvent("u1", PremiumSource.MANUAL, null, "admin", AT, null), 4);
        policy.on(new UserEvent.UserAccountDeletedEvent("u1", "d1", AT, null));

        verify(commands).send(RecordUserRegistrationCommand.of("u1", 0, AT));
        verify(commands).send(RecordUserSuspensionCommand.of("u1", UNTIL, 1, AT));
        verify(commands).send(RecordUserReinstatementCommand.of("u1", 2, AT));
        verify(commands).send(RecordUserPremiumCommand.of("u1", true, UNTIL, 3, AT));
        verify(commands).send(RecordUserPremiumCommand.of("u1", false, null, 4, AT));
        verify(commands).send(DeleteUserStatusCommand.of("u1", AT));
    }
}
