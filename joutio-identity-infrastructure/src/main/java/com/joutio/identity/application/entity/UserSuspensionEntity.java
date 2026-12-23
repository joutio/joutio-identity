package com.joutio.identity.application.entity;

import com.joutio.identity.application.aggregate.UserAggregate;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Une suspension du compte, gardée dans l'historique de l'agrégat : effective tant qu'elle n'est ni levée ni échue. */
public class UserSuspensionEntity implements Entity<UserAggregate, UserSuspensionIdentifier> {

    private final UserSuspensionIdentifier id;
    private final @Nullable Instant suspendedUntil;
    private @Nullable Instant reinstatedAt;

    /** {@code suspendedUntil} nul : sans échéance. */
    public UserSuspensionEntity(UserSuspensionIdentifier id, @Nullable Instant suspendedUntil) {
        this.id = id;
        this.suspendedUntil = suspendedUntil;
    }

    @Override
    public UserSuspensionIdentifier getId() {
        return id;
    }

    public boolean isEffective(Instant now) {
        if (reinstatedAt != null) {
            return false;
        }
        return suspendedUntil == null || suspendedUntil.isAfter(now);
    }

    public boolean isReinstated() {
        return reinstatedAt != null;
    }

    public void reinstate(Instant at) {
        this.reinstatedAt = at;
    }

    /** Une entité se reconnaît à son identité. */
    @Override
    public boolean equals(Object other) {
        return other instanceof UserSuspensionEntity entity && id.equals(entity.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
