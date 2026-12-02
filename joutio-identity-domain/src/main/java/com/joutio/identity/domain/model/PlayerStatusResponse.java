package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Ce que les autres joueurs voient du compte ({@link com.joutio.identity.domain.query.UserQuery.GetPlayerStatusQuery}) :
 * suspendu ou non, Premium ou non. Les échéances permettent au lecteur de juger à son heure ; jamais le motif ni l'origine
 * du droit.
 *
 * @param suspendedUntil échéance de la suspension en cours ({@code null} : définitive, ou aucune)
 * @param premium        un droit Premium est accordé
 * @param premiumUntil   échéance de ce droit, {@code null} : sans échéance ou aucun droit
 * @param version        séquence du dernier événement de l'agrégat appliqué
 */
public record PlayerStatusResponse(
        String userId,
        AccountStatus status,
        @Nullable Instant suspendedUntil,
        boolean premium,
        @Nullable Instant premiumUntil,
        long version
) {

    public static PlayerStatusResponse of(User user) {
        UserSuspension suspension = user.status() == AccountStatus.SUSPENDED ? user.suspension() : null;
        UserPremium premium = user.premium();
        return new PlayerStatusResponse(user.userId(), user.status(),
                suspension == null ? null : suspension.suspendedUntil(), premium != null,
                premium == null ? null : premium.premiumUntil(), user.version());
    }
}
