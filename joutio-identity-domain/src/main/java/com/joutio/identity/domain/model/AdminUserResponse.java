package com.joutio.identity.domain.model;

import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Ligne d'un joueur dans la console : compte et compteurs de signalements, joints par identity. Le pseudonyme et
 * l'avatar viennent de la ressource {@code profile}.
 */
public record AdminUserResponse(
        String userId,
        String email,
        AccountStatus status,
        boolean suspended,
        @Nullable Instant suspendedUntil,
        Instant createdAt,
        boolean protectedAccount,
        int openReportCount,
        int totalReportCount,
        @Nullable Instant lastReportedAt
) {

    public static AdminUserResponse of(User user, @Nullable UserReportCount count, Instant now) {
        UserSuspension suspension = user.suspension();
        return new AdminUserResponse(
                user.userId(),
                user.email(),
                user.status(),
                user.suspended(now),
                suspension == null ? null : suspension.suspendedUntil(),
                user.createdAt(),
                JoutioConstants.SYSTEM_USER_ID.equals(user.userId()),
                count == null ? 0 : count.openCount(),
                count == null ? 0 : count.totalCount(),
                count == null ? null : count.lastReportedAt());
    }
}
