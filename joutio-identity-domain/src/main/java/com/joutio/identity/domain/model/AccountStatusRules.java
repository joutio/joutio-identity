package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Une suspension temporaire dont l'échéance est passée ne compte plus, même avant la réintégration du balayeur. */
public interface AccountStatusRules {

    static boolean isSuspended(AccountStatus status, @Nullable Instant suspendedUntil, Instant now) {
        if (status != AccountStatus.SUSPENDED) {
            return false;
        }
        if (suspendedUntil == null) {
            return true;
        }
        return suspendedUntil.isAfter(now);
    }
}
