package com.joutio.identity.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;

import org.jmolecules.ddd.types.ValueObject;

import java.time.Instant;

/**
 * Code à usage unique qui confirme la suppression d'un compte. Séparé des codes de connexion : il n'ouvre jamais de
 * session. Seul son hash est persisté.
 */
public record AccountDeletionCode(
        EmailAddress email,
        UserIdentifier userId,
        String codeHash,
        int attempts,
        Instant expiresAt,
        Instant createdAt,
        Instant consumedAt
) implements ValueObject {

    public boolean isActive(Instant now) {
        return consumedAt == null && now.isBefore(expiresAt);
    }

    public boolean hasAttemptsLeft() {
        return attempts < LoginCodeRules.MAX_ATTEMPTS;
    }

    /** Demandé il y a moins de {@link LoginCodeRules#RESEND_COOLDOWN}. */
    public boolean isRecent(Instant now) {
        return createdAt.isAfter(now.minus(LoginCodeRules.RESEND_COOLDOWN));
    }

    public AccountDeletionCode withFailedAttempt() {
        return new AccountDeletionCode(email, userId, codeHash, attempts + 1, expiresAt, createdAt, consumedAt);
    }

    public AccountDeletionCode consume(Instant now) {
        return new AccountDeletionCode(email, userId, codeHash, attempts, expiresAt, createdAt, now);
    }
}
