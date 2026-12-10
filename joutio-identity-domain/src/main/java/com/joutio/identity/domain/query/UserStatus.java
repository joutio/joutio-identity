package com.joutio.identity.domain.query;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * Ce que les autres joueurs voient du compte (ressource {@code user-status}) : suspendu ou non, Premium ou non. Les
 * échéances laissent le lecteur juger à son heure ; jamais le motif de la suspension ni l'origine du droit. Lu depuis
 * le compte ({@link #of(User)}) ; un compte supprimé n'a plus de statut.
 *
 * @param version version du compte : peut sauter, les faits privés du compte ne poussent pas le statut
 */
@QueryModel
public record UserStatus(
        UserIdentifier userId,
        AccountStatus status,
        @Nullable Instant suspendedUntil,
        boolean premium,
        @Nullable Instant premiumUntil,
        long version
) {

    /** La part publique du compte. */
    public static UserStatus of(User user) {
        UserPremium current = user.currentPremium();
        boolean premium = current != null;
        Instant premiumUntil = null;
        if (premium) {
            premiumUntil = current.premiumUntil();
        }
        return new UserStatus(user.userId(), user.status(), user.suspendedUntil(), premium, premiumUntil,
                user.version());
    }

    /** Vrai si les autres joueurs voient la même chose, quelle que soit la version. */
    public boolean sameForOthers(UserStatus other) {
        return status == other.status
                && Objects.equals(suspendedUntil, other.suspendedUntil)
                && premium == other.premium
                && Objects.equals(premiumUntil, other.premiumUntil);
    }
}
