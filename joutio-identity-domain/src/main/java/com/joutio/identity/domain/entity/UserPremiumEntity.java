package com.joutio.identity.domain.entity;

import com.joutio.identity.domain.aggregate.UserAggregate;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Un droit Premium du compte, gardé dans l'historique de l'agrégat : actif tant qu'il n'est ni retiré ni échu. */
public class UserPremiumEntity implements Entity<UserAggregate, UserPremiumIdentifier> {

    private final UserPremiumIdentifier id;
    private final @Nullable Instant premiumUntil;
    private @Nullable Instant revokedAt;

    /** {@code premiumUntil} nul : sans échéance. */
    public UserPremiumEntity(UserPremiumIdentifier id, @Nullable Instant premiumUntil) {
        this.id = id;
        this.premiumUntil = premiumUntil;
    }

    @Override
    public UserPremiumIdentifier getId() {
        return id;
    }

    public boolean isActive(Instant now) {
        if (revokedAt != null) {
            return false;
        }
        return premiumUntil == null || premiumUntil.isAfter(now);
    }

    public void revoke(Instant at) {
        this.revokedAt = at;
    }

    /** Une entité se reconnaît à son identité. */
    @Override
    public boolean equals(Object other) {
        return other instanceof UserPremiumEntity entity && id.equals(entity.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
