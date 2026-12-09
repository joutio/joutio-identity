package com.joutio.identity.infrastructure.in.scheduler;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SuspensionExpirySweeperTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final CommandGateway commands = mock(CommandGateway.class);
    private final SuspensionExpirySweeper sweeper = new SuspensionExpirySweeper(users, commands);

    @Test
    void expiredSuspensions_areReinstatedBySystem() {
        when(users.findExpiredSuspensions(any())).thenReturn(List.of(USER));
        when(commands.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        sweeper.reinstateExpiredSuspensions();

        ArgumentCaptor<UserCommand.ReinstateUserCommand> captor =
                ArgumentCaptor.forClass(UserCommand.ReinstateUserCommand.class);
        verify(commands).send(captor.capture());
        UserCommand.ReinstateUserCommand command = captor.getValue();
        assertThat(command.userId()).isEqualTo(USER);
        assertThat(command.reason()).isEqualTo(SuspensionReinstatementReason.EXPIRED);
        assertThat(command.requestedBy()).isEqualTo(new UserIdentifier(JoutioConstants.SYSTEM_USER_ID));
    }

    @Test
    void noExpiredSuspension_sendsNoCommand() {
        when(users.findExpiredSuspensions(any())).thenReturn(List.of());

        sweeper.reinstateExpiredSuspensions();

        verify(commands, never()).send(any());
    }
}
