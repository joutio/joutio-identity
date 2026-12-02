package com.joutio.identity.domain.model;

import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Compte vu par la console : statut, dernière suspension et droit Premium (sans date de naissance). */
public record AdminAccountResponse(
        String userId,
        String email,
        Instant createdAt,
        AccountStatus status,
        boolean suspended,
        @Nullable Instant suspendedUntil,
        @Nullable UserSuspensionReason suspensionReason,
        @Nullable String suspensionNote,
        @Nullable Instant suspendedAt,
        @Nullable String suspendedBy,
        @Nullable Instant reinstatedAt,
        @Nullable String reinstatedBy,
        @Nullable SuspensionReinstatementReason reinstatementReason,
        @Nullable String reinstatementNote,
        boolean protectedAccount,
        boolean premium,
        @Nullable Instant premiumUntil,
        @Nullable PremiumSource premiumSource,
        @Nullable Instant premiumGrantedAt,
        @Nullable String premiumGrantedBy
) {

    public static AdminAccountResponse of(User user, Instant now) {
        UserSuspension suspension = user.suspension();
        UserPremium premium = user.premium();
        return new AdminAccountResponse(
                user.userId(),
                user.email(),
                user.createdAt(),
                user.status(),
                user.suspended(now),
                suspension == null ? null : suspension.suspendedUntil(),
                suspension == null ? null : suspension.reason(),
                suspension == null ? null : suspension.note(),
                suspension == null ? null : suspension.suspendedAt(),
                suspension == null ? null : suspension.suspendedBy(),
                suspension == null ? null : suspension.reinstatedAt(),
                suspension == null ? null : suspension.reinstatedBy(),
                suspension == null ? null : suspension.reinstatementReason(),
                suspension == null ? null : suspension.reinstatementNote(),
                JoutioConstants.SYSTEM_USER_ID.equals(user.userId()),
                user.premiumActive(now),
                premium == null ? null : premium.premiumUntil(),
                premium == null ? null : premium.source(),
                premium == null ? null : premium.grantedAt(),
                premium == null ? null : premium.grantedBy());
    }
}
