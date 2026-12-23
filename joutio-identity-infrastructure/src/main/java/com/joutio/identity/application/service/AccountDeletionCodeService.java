package com.joutio.identity.application.service;

import com.joutio.identity.application.port.out.AccountDeletionCodeRepositoryPort;
import com.joutio.identity.application.port.out.EmailSenderPort;
import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.model.AccountDeletionCode;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.LoginCodeRules;
import com.joutio.identity.domain.query.User;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/**
 * Codes OTP qui confirment la suppression d'un compte. Séparés des codes de connexion : un code de suppression
 * n'ouvre jamais de session.
 */
@Service
@Component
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
        EmailAddress normalized = new EmailAddress(email);
        if (JoutioConstants.SYSTEM_USER_EMAIL.equalsIgnoreCase(normalized.value())) {
            return;
        }
        Optional<User> user = users.findByEmail(normalized);
        if (user.isEmpty() || user.get().status() != AccountStatus.ACTIVE) {
            return;
        }
        Instant now = Instant.now();
        Optional<AccountDeletionCode> existing = codes.findByEmail(normalized);
        if (existing.isPresent() && existing.get().isRecent(now)) {
            logger.info("Account deletion code requested too soon - ignored");
            return;
        }

        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        codes.save(new AccountDeletionCode(
                normalized,
                user.get().userId(),
                passwordEncoder.encode(code),
                0,
                now.plus(LoginCodeRules.TTL),
                now,
                null));
        try {
            emailSender.sendAccountDeletionCode(normalized, code, LoginCodeRules.TTL);
        } catch (RuntimeException exception) {
            codes.deleteByEmail(normalized);
            logger.error("Failed to send account deletion code", exception);
        }
    }

    /** Vérifie et consomme le code. Toute erreur est volontairement générique. */
    public void verifyCode(String email, String code) {
        EmailAddress normalized = new EmailAddress(email);
        Instant now = Instant.now();
        AccountDeletionCode stored = codes.findByEmail(normalized)
                .orElseThrow(() -> new UserProblems.InvalidAccountDeletionCodeProblem(normalized.value()));
        if (!stored.isActive(now) || !stored.hasAttemptsLeft()) {
            throw new UserProblems.InvalidAccountDeletionCodeProblem(normalized.value());
        }
        if (code == null || !passwordEncoder.matches(code, stored.codeHash())) {
            codes.save(stored.withFailedAttempt());
            throw new UserProblems.InvalidAccountDeletionCodeProblem(normalized.value());
        }
        codes.save(stored.consume(now));
    }
}
