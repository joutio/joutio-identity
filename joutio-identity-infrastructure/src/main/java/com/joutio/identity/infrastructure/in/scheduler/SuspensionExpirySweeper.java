package com.joutio.identity.infrastructure.in.scheduler;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Réintègre les comptes dont la suspension temporaire est échue. Les lectures jugent déjà l'échéance à leur heure ; ce
 * balayeur produit le fait durable. Idempotent et multi-réplique : l'agrégat ignore une réintégration en double.
 */
@Component
public class SuspensionExpirySweeper {

    private static final Logger logger = LoggerFactory.getLogger(SuspensionExpirySweeper.class);
    private static final String NOTE = "Suspension expirée";
    private static final UserIdentifier SYSTEM = new UserIdentifier(JoutioConstants.SYSTEM_USER_ID);

    private final UserRepositoryPort users;
    private final CommandGateway commands;

    public SuspensionExpirySweeper(UserRepositoryPort users, CommandGateway commands) {
        this.users = users;
        this.commands = commands;
    }

    @Scheduled(fixedDelayString = "${joutio.account-suspension.sweep-interval-ms:60000}")
    public void reinstateExpiredSuspensions() {
        Instant now = Instant.now();
        for (UserIdentifier userId : users.findExpiredSuspensions(now)) {
            UserCommand.ReinstateUserCommand command = new UserCommand.ReinstateUserCommand(
                    userId,
                    SuspensionReinstatementReason.EXPIRED,
                    NOTE,
                    SYSTEM,
                    now);
            commands.send(command).whenComplete((result, error) -> {
                if (error != null) {
                    logger.warn("Unable to reinstate expired suspension for user {}: {}", userId, error.getMessage());
                }
            });
        }
    }
}
