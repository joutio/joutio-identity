package com.joutio.identity.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Dossier d'un joueur dans la console : le compte (sans date de naissance), sa suspension en cours, son dernier droit
 * Premium non retiré et son droit effectif au moment de la lecture, l'historique de ses suspensions et de ses droits
 * Premium (du plus ancien au plus récent, notes internes comprises) et ses signalements reçus, du plus récent au plus
 * ancien.
 */
@QueryModel
public record AdminUserDetail(
        AdminUser user,
        @Nullable UserSuspension currentSuspension,
        @Nullable UserPremium currentPremium,
        boolean premium,
        List<UserSuspension> suspensions,
        List<UserPremium> premiums,
        List<UserReport> reports
) {

    public AdminUserDetail {
        suspensions = List.copyOf(suspensions);
        premiums = List.copyOf(premiums);
        reports = List.copyOf(reports);
    }
}
