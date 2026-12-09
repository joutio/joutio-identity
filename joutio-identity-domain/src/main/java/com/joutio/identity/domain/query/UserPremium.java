package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.PremiumRules;
import com.joutio.identity.domain.model.PremiumSource;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Un droit Premium de l'historique du compte (console), avec ses auteurs et la note de retrait. {@code premiumUntil}
 * nul = sans échéance ; un droit échu ou retiré reste dans l'historique.
 */
@QueryModel
public record UserPremium(
        UserPremiumIdentifier premiumId,
        PremiumSource source,
        @Nullable Instant premiumUntil,
        UserIdentifier grantedBy,
        Instant grantedAt,
        @Nullable Instant revokedAt,
        @Nullable UserIdentifier revokedBy,
        @Nullable ModerationNote revocationNote
) {

    public UserPremium revoked(Instant at, UserIdentifier by, @Nullable ModerationNote note) {
        return new UserPremium(premiumId, source, premiumUntil, grantedBy, grantedAt, at, by, note);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isActive(Instant now) {
        return !isRevoked() && PremiumRules.isActive(source, premiumUntil, now);
    }
}
