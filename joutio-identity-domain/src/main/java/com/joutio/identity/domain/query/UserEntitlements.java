package com.joutio.identity.domain.query;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.PremiumSource;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Droits effectifs d'un compte, lus par le BFF quand il prépare une commande qui en dépend. {@code premium} est faux
 * pour un compte suspendu ; {@code premiumUntil} et {@code source} décrivent le droit accordé, s'il existe.
 */
@QueryModel
public record UserEntitlements(
        UserIdentifier userId,
        boolean premium,
        @Nullable Instant premiumUntil,
        @Nullable PremiumSource source
) {

    public static UserEntitlements of(User user, Instant now) {
        UserPremium granted = user.currentPremium();
        if (user.suspended(now) || granted == null) {
            return new UserEntitlements(user.userId(), false, null, null);
        }
        return new UserEntitlements(user.userId(), user.premiumActive(now), granted.premiumUntil(), granted.source());
    }
}
