package com.joutio.identity.domain.model;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Dossier d'un joueur dans la console : compte et signalements reçus, du plus récent au plus ancien. Le pseudonyme
 * des signalants et le profil viennent de la ressource {@code profile}.
 */
public record AdminUserDetailResponse(AdminAccountResponse account, List<UserReport> reports) {

    public AdminUserDetailResponse {
        reports = reports == null ? List.of() : List.copyOf(reports);
    }

    public static AdminUserDetailResponse of(User user, List<UserReport> reports, Instant now) {
        return new AdminUserDetailResponse(AdminAccountResponse.of(user, now), reports.stream()
                .sorted(Comparator.comparing(UserReport::createdAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList());
    }
}
