package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Règles pures du droit Premium : un droit est une source et une échéance ({@code null} : sans échéance). */
public interface PremiumRules {

    /**
     * Deadline de l'échéance d'un droit ({@code premiumUntil}), programmée par le compte à l'octroi : elle émet
     * {@code UserPremiumExpiredEvent}, sauf si le droit a été retiré avant.
     */
    String EXPIRY_DEADLINE = "premium-expiry";

    /** Actif si accordé ({@code source} non nulle) et sans échéance ou d'échéance future. */
    static boolean isActive(@Nullable PremiumSource source, @Nullable Instant premiumUntil, Instant now) {
        if (source == null) {
            return false;
        }
        if (premiumUntil == null) {
            return true;
        }
        return premiumUntil.isAfter(now);
    }

    /** Droit effectif : un compte suspendu ou supprimé n'exerce aucun droit Premium, même accordé. */
    static boolean isEffective(AccountStatus status,
                               @Nullable Instant suspendedUntil,
                               @Nullable PremiumSource source,
                               @Nullable Instant premiumUntil,
                               Instant now) {
        if (status == AccountStatus.DELETED) {
            return false;
        }
        if (AccountStatusRules.isSuspended(status, suspendedUntil, now)) {
            return false;
        }
        return isActive(source, premiumUntil, now);
    }
}
