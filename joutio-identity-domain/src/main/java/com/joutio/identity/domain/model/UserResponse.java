package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Le compte, tel que le BFF le contrôle à chaque requête : statut, suspension, droit Premium. Résultat initial de
 * {@link com.joutio.identity.domain.query.UserQuery.GetUserQuery}, puis émis entier par la projection à chaque
 * écriture du compte.
 *
 * @param suspendedUntil   échéance de la suspension en cours ({@code null} : définitive, ou aucune)
 * @param suspensionReason motif de la suspension en cours, jamais la note de modération
 * @param premiumSource    origine du droit Premium accordé, {@code null} sans droit
 * @param premiumUntil     échéance de ce droit, {@code null} : sans échéance
 * @param version          séquence du dernier événement de l'agrégat appliqué
 */
public record UserResponse(
        String userId,
        AccountStatus status,
        @Nullable Instant suspendedUntil,
        @Nullable UserSuspensionReason suspensionReason,
        @Nullable PremiumSource premiumSource,
        @Nullable Instant premiumUntil,
        long version
) {

    public static UserResponse of(User user) {
        UserSuspension suspension = user.status() == AccountStatus.SUSPENDED ? user.suspension() : null;
        UserPremium premium = user.premium();
        return new UserResponse(
                user.userId(),
                user.status(),
                suspension == null ? null : suspension.suspendedUntil(),
                suspension == null ? null : suspension.reason(),
                premium == null ? null : premium.source(),
                premium == null ? null : premium.premiumUntil(),
                user.version());
    }

    public boolean deleted() {
        return status == AccountStatus.DELETED;
    }

    /** Droit Premium effectif : accordé, non échu, et compte ni suspendu ni supprimé. */
    public boolean premium(Instant now) {
        return premiumSource != null && PremiumRules.isEffective(status, suspendedUntil,
                new UserPremium(premiumSource, premiumUntil, null, null), now);
    }

    /** Suspension effective : une suspension temporaire échue ne compte plus. */
    public boolean suspended(Instant now) {
        return AccountStatusRules.isSuspended(status, suspendedUntil, now);
    }
}
