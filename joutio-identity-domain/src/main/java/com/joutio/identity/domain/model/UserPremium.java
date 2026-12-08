package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Droit Premium porté par un compte. {@code premiumUntil} nul = sans échéance.
 *
 * <p>Un droit échu reste stocké (historique) mais n'est plus actif ; un compte suspendu n'exerce
 * jamais Premium, ce que vérifient les lecteurs (voir {@link PremiumRules}).</p>
 */
public record UserPremium(
        PremiumSource source,
        @Nullable Instant premiumUntil,
        @Nullable String grantedBy,
        @Nullable Instant grantedAt
) {
}
