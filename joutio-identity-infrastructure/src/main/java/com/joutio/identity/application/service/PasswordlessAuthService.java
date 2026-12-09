package com.joutio.identity.application.service;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.LoginCode;
import com.joutio.identity.domain.model.LoginCodeRules;
import com.joutio.identity.domain.port.in.PasswordlessAuthUseCase;
import com.joutio.identity.domain.port.in.UserCommandUseCase;
import com.joutio.identity.domain.port.out.EmailSenderPort;
import com.joutio.identity.domain.port.out.LoginCodeRepositoryPort;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.User;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;

/**
 * Authentification passwordless par code à usage unique (OTP email).
 *
 * <p>Anti-énumération : {@link #requestCode(String)} réussit toujours et n'envoie un email que pour les comptes
 * éligibles. Le premier login crée le compte.</p>
 */
@Service
public class PasswordlessAuthService implements PasswordlessAuthUseCase {

    private static final Logger logger = LoggerFactory.getLogger(PasswordlessAuthService.class);

    private final LoginCodeRepositoryPort loginCodes;
    private final EmailSenderPort emailSender;
    private final UserRepositoryPort users;
    private final UserCommandUseCase userCommands;
    private final PasswordEncoder passwordEncoder;
    private final RegisteredUserWaiter registeredUserWaiter;
    private final LoginCodeSettings settings;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordlessAuthService(LoginCodeRepositoryPort loginCodes,
                                   EmailSenderPort emailSender,
                                   UserRepositoryPort users,
                                   UserCommandUseCase userCommands,
                                   PasswordEncoder passwordEncoder,
                                   RegisteredUserWaiter registeredUserWaiter,
                                   LoginCodeSettings settings) {
        this.loginCodes = loginCodes;
        this.emailSender = emailSender;
        this.users = users;
        this.userCommands = userCommands;
        this.passwordEncoder = passwordEncoder;
        this.registeredUserWaiter = registeredUserWaiter;
        this.settings = settings;
        if (settings.loadTestEnabled()) {
            logger.warn("Load-test login enabled: emails @{} receive a fixed code without email delivery",
                    settings.loadTestEmailDomain());
        }
    }

    @Override
    public void requestCode(String email) {
        String normalized = normalize(email);
        if (JoutioConstants.SYSTEM_USER_EMAIL.equalsIgnoreCase(normalized)) {
            logger.info("Login code requested for the system account - ignored");
            return;
        }

        Instant now = Instant.now();
        Optional<LoginCode> existing = loginCodes.findByEmail(normalized);
        if (existing.isPresent() && isTooSoon(existing.get(), now)) {
            logger.info("Login code requested too soon - ignored");
            return;
        }

        boolean synthetic = settings.isLoadTestEmail(normalized);
        String code = generateCode(synthetic);
        LoginCode loginCode = new LoginCode(
                normalized,
                passwordEncoder.encode(code),
                0,
                now.plus(LoginCodeRules.TTL),
                now,
                null);
        loginCodes.save(loginCode);

        if (synthetic) {
            // Joueur synthétique (campagne de charge) : aucun email, le code est connu du générateur.
            return;
        }
        try {
            emailSender.sendLoginCode(normalized, code, LoginCodeRules.TTL);
        } catch (RuntimeException exception) {
            // Anti-énumération : l'échec d'envoi reste invisible. Le code est retiré pour ne pas bloquer une nouvelle
            // tentative par le délai entre deux demandes.
            loginCodes.deleteByEmail(normalized);
            logger.error("Failed to send login code", exception);
        }
    }

    @Override
    public AuthenticatedUser verifyCode(String email, String code) {
        String normalized = normalize(email);
        Instant now = Instant.now();

        LoginCode loginCode = loginCodes.findByEmail(normalized)
                .orElseThrow(() -> new UserProblems.InvalidLoginCodeProblem(normalized));
        if (!loginCode.isActive(now) || !loginCode.hasAttemptsLeft()) {
            throw new UserProblems.InvalidLoginCodeProblem(normalized);
        }
        if (code == null || !passwordEncoder.matches(code, loginCode.codeHash())) {
            loginCodes.save(loginCode.withFailedAttempt());
            throw new UserProblems.InvalidLoginCodeProblem(normalized);
        }
        loginCodes.save(loginCode.consume(now));

        Optional<User> existing = users.findByEmail(normalized);
        if (existing.isEmpty()) {
            UserIdentifier userId = register(normalized, now);
            return new AuthenticatedUser(userId, normalized);
        }
        User user = existing.get();
        if (user.suspended(now)) {
            logger.warn("Login refused for suspended user: userId={}", user.userId());
            throw UserProblems.AccountSuspendedProblem.of(user);
        }
        return new AuthenticatedUser(user.userId(), user.email());
    }

    /** Inscrit le compte ; sur une inscription concurrente (sociale), rend le compte déjà créé. */
    private UserIdentifier register(String email, Instant now) {
        UserIdentifier userId = new UserIdentifier(UUID.randomUUID().toString());
        try {
            userCommands.register(new UserCommand.RegisterUserCommand(userId, email, null, now)).join();
            registeredUserWaiter.awaitReadable(userId);
            return userId;
        } catch (CompletionException exception) {
            return users.findByEmail(email)
                    .map(User::userId)
                    .orElseThrow(() -> exception);
        }
    }

    private static boolean isTooSoon(LoginCode code, Instant now) {
        Duration age = Duration.between(code.createdAt(), now);
        return code.isActive(now) && age.compareTo(LoginCodeRules.RESEND_COOLDOWN) < 0;
    }

    private String generateCode(boolean synthetic) {
        if (synthetic) {
            return settings.loadTestCode();
        }
        if (!settings.devFixedCode().isBlank()) {
            return settings.devFixedCode();
        }
        int bound = (int) Math.pow(10, LoginCodeRules.CODE_LENGTH);
        int value = secureRandom.nextInt(bound);
        return String.format("%0" + LoginCodeRules.CODE_LENGTH + "d", value);
    }

    private static String normalize(String email) {
        if (email == null || email.isBlank()) {
            throw new UserProblems.InvalidEmailFormatProblem(UserProblems.UNKNOWN_USER, email);
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
