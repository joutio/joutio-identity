package com.joutio.identity.application.service;

import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.model.AccountDeletionCode;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.LoginCodeRules;
import com.joutio.identity.domain.port.out.AccountDeletionCodeRepositoryPort;
import com.joutio.identity.domain.port.out.EmailSenderPort;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.User;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/**
 * Codes OTP qui confirment la suppression d'un compte. Séparés des codes de connexion : un code de suppression
 * n'ouvre jamais de session.
 */
@Service
public class AccountDeletionCodeService {

    private static final Logger logger = LoggerFactory.getLogger(AccountDeletionCodeService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountDeletionCodeRepositoryPort codes;
    private final PasswordEncoder passwordEncoder;
    private final EmailSenderPort emailSender;
    private final UserRepositoryPort users;

    public AccountDeletionCodeService(AccountDeletionCodeRepositoryPort codes,
                                      PasswordEncoder passwordEncoder,
                                      EmailSenderPort emailSender,
                                      UserRepositoryPort users) {
        this.codes = codes;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
        this.users = users;
    }

    /** Envoie un code ; reste silencieux si le compte n'existe pas, n'est pas actif ou vient d'en recevoir un. */
    public void requestCode(String email) {
        Optional<String> normalized = normalize(email);
        if (normalized.isEmpty() || JoutioConstants.SYSTEM_USER_EMAIL.equalsIgnoreCase(normalized.get())) {
            return;
        }
        Optional<User> user = users.findByEmail(normalized.get());
        if (user.isEmpty() || user.get().status() != AccountStatus.ACTIVE) {
            return;
        }
        Instant now = Instant.now();
        Optional<AccountDeletionCode> existing = codes.findByEmail(normalized.get());
        if (existing.isPresent() && existing.get().isRecent(now)) {
            logger.info("Account deletion code requested too soon - ignored");
            return;
        }

        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        codes.save(new AccountDeletionCode(
                normalized.get(),
                user.get().userId(),
                passwordEncoder.encode(code),
                0,
                now.plus(LoginCodeRules.TTL),
                now,
                null));
        try {
            emailSender.sendAccountDeletionCode(normalized.get(), code, LoginCodeRules.TTL);
        } catch (RuntimeException exception) {
            codes.deleteByEmail(normalized.get());
            logger.error("Failed to send account deletion code", exception);
        }
    }

    /** Vérifie et consomme le code. Toute erreur est volontairement générique. */
    public void verifyCode(String email, String code) {
        String normalized = normalize(email).orElse("");
        Instant now = Instant.now();
        AccountDeletionCode stored = codes.findByEmail(normalized)
                .orElseThrow(() -> new UserProblems.InvalidAccountDeletionCodeProblem(normalized));
        if (!stored.isActive(now) || !stored.hasAttemptsLeft()) {
            throw new UserProblems.InvalidAccountDeletionCodeProblem(normalized);
        }
        if (code == null || !passwordEncoder.matches(code, stored.codeHash())) {
            codes.save(stored.withFailedAttempt());
            throw new UserProblems.InvalidAccountDeletionCodeProblem(normalized);
        }
        codes.save(stored.consume(now));
    }

    private static Optional<String> normalize(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(email.trim().toLowerCase(Locale.ROOT));
    }
}
