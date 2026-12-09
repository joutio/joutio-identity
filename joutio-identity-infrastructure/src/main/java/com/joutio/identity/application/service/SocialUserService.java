package com.joutio.identity.application.service;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.port.in.UserCommandUseCase;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Résolution d'un compte depuis une identité sociale (Google, Facebook), partagée par la connexion navigateur et la
 * connexion native mobile : création au premier login, liaison du provider à un compte existant (même email), refus
 * d'un compte suspendu.
 */
@Service
public class SocialUserService {

    private static final Logger logger = LoggerFactory.getLogger(SocialUserService.class);

    private final UserRepositoryPort users;
    private final UserCommandUseCase userCommands;
    private final RegisteredUserWaiter registeredUserWaiter;

    public SocialUserService(UserRepositoryPort users,
                             UserCommandUseCase userCommands,
                             RegisteredUserWaiter registeredUserWaiter) {
        this.users = users;
        this.userCommands = userCommands;
        this.registeredUserWaiter = registeredUserWaiter;
    }

    /**
     * Le compte de l'email social, créé si nécessaire.
     *
     * @throws UserProblems.AccountSuspendedProblem si le compte est suspendu
     */
    public User resolveOrCreate(String rawEmail, SocialProvider provider) {
        String email = normalize(rawEmail);
        Instant now = Instant.now();
        Optional<User> existing = users.findByEmail(email);
        if (existing.isPresent()) {
            return signIn(existing.get(), provider, now);
        }

        logger.info("Creating new user from social provider: provider={}", provider);
        UserIdentifier userId = new UserIdentifier(UUID.randomUUID().toString());
        try {
            userCommands.register(new UserCommand.RegisterUserCommand(userId, email, provider, now)).join();
            registeredUserWaiter.awaitReadable(userId);
            return users.findById(userId).orElseThrow();
        } catch (RuntimeException exception) {
            // Inscription concurrente : le compte existe déjà.
            User concurrent = users.findByEmail(email).orElseThrow(() -> exception);
            return signIn(concurrent, provider, now);
        }
    }

    private User signIn(User user, SocialProvider provider, Instant now) {
        if (user.suspended(now)) {
            logger.warn("Social login refused for suspended user: userId={}", user.userId());
            throw UserProblems.AccountSuspendedProblem.of(user);
        }
        if (!user.linkedSocialAccounts().contains(provider)) {
            link(user.userId(), provider, now);
        }
        return user;
    }

    private void link(UserIdentifier userId, SocialProvider provider, Instant now) {
        try {
            userCommands.linkSocialProvider(new UserCommand.LinkSocialProviderCommand(userId, provider, now)).join();
        } catch (RuntimeException exception) {
            logger.warn("Failed to link provider {} to user {}: {}", provider, userId, exception.getMessage());
        }
    }

    private static String normalize(String email) {
        if (email == null || email.isBlank()) {
            throw new UserProblems.SocialEmailMissingProblem();
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
