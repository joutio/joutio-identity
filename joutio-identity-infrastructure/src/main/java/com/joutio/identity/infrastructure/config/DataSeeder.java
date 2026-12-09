package com.joutio.identity.infrastructure.config;

import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.port.in.UserCommandUseCase;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import java.time.Instant;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.identity.infrastructure.properties.AppProperties;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.modelling.command.AggregateStreamCreationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletionException;

/**
 * DataSeeder - Initialise le compte système au démarrage.
 * <p>
 * Le compte système (admin + bot) ne possède aucun credential : il ne peut pas se connecter.
 * Idempotent y compris vis-à-vis de l'event store : si l'agrégat existe déjà
 * (mais que la projection read-model n'est pas encore visible), la tentative de
 * création échoue sur {@link AggregateStreamCreationException} et est ignorée.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataSeeder.class);
    private final UserCommandUseCase userCommands;
    private final UserRepositoryPort users;
    private final boolean seedDataEnabled;

    public DataSeeder(UserCommandUseCase userCommands,
                      UserRepositoryPort users,
                      AppProperties properties) {
        this.userCommands = userCommands;
        this.users = users;
        this.seedDataEnabled = properties.seedData().enabled();
    }

    @Override
    public void run(String... args) {
        if (!seedDataEnabled) {
            logger.info("Data seeding is disabled (app.seed-data.enabled=false)");
            return;
        }

        logger.info("=== Starting System User Seeding ===");

        seedSystemUser();

        logger.info("=== System User Seeding Completed ===");
    }

    private void seedSystemUser() {
        UserIdentifier userId = new UserIdentifier(JoutioConstants.SYSTEM_USER_ID);

        if (users.existsById(userId)) {
            logger.info("System user already exists, skipping creation");
            return;
        }

        logger.info("Creating system user: {}", JoutioConstants.SYSTEM_USER_EMAIL);

        try {
            UserCommand.RegisterUserCommand command = new UserCommand.RegisterUserCommand(
                    userId,
                    new EmailAddress(JoutioConstants.SYSTEM_USER_EMAIL),
                    null,
                    Instant.now());
            userCommands.register(command).join();
            logger.info("✓ System user created: {}", userId);
        } catch (CompletionException exception) {
            if (isAggregateAlreadyExists(exception)) {
                logger.info("System user already exists in the event store, skipping creation");
            } else {
                logger.error("Failed to seed system user", exception);
            }
        }
    }

    private boolean isAggregateAlreadyExists(Throwable throwable) {
        Throwable cause = throwable;
        while (cause != null) {
            if (cause instanceof AggregateStreamCreationException) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }
}
