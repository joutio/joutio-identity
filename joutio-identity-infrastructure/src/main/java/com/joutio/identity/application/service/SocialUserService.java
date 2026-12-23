package com.joutio.identity.application.service;

import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.query.User;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Résolution d'un compte depuis une identité sociale (Google, Facebook), partagée par la connexion navigateur et la
 * connexion native mobile : création au premier login, liaison du provider à un compte existant (même email). La
 * connexion qui suit ({@code SignInService}) refuse un compte suspendu.
 */
@Service
@Component
public class SocialUserService {

    private static final Logger logger = LoggerFactory.getLogger(SocialUserService.class);

    private final UserRepositoryPort users;
    private final CommandGateway commands;
    private final ProjectedUserCommands accounts;

    public SocialUserService(UserRepositoryPort users,
                             CommandGateway commands,
                             ProjectedUserCommands accounts) {
        this.users = users;
        this.commands = commands;
        this.accounts = accounts;
    }

    /** Le compte de l'email social, créé si nécessaire. */
    public User resolveOrCreate(String rawEmail, SocialProvider provider) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new UserProblems.SocialEmailMissingProblem();
        }
        EmailAddress email = new EmailAddress(rawEmail);
        Optional<User> existing = users.findByEmail(email);
        if (existing.isPresent()) {
            return linked(existing.get(), provider);
        }

        logger.info("Creating new user from social provider: provider={}", provider);
        UserIdentifier userId = new UserIdentifier(UUID.randomUUID().toString());
        try {
            accounts.send(new UserCommand.RegisterUserCommand(userId, email, provider), _ -> true);
            return users.findById(userId).orElseThrow();
        } catch (CommandExecutionException exception) {
            // Inscription concurrente : le compte existe déjà.
            User concurrent = users.findByEmail(email).orElseThrow(() -> exception);
            return linked(concurrent, provider);
        }
    }

    private User linked(User user, SocialProvider provider) {
        if (!user.linkedSocialAccounts().contains(provider)) {
            link(user.userId(), provider);
        }
        return user;
    }

    private void link(UserIdentifier userId, SocialProvider provider) {
        try {
            commands.send(new UserCommand.LinkSocialProviderCommand(userId, provider)).join();
        } catch (RuntimeException exception) {
            logger.warn("Failed to link provider {} to user {}: {}", provider, userId, exception.getMessage());
        }
    }
}
