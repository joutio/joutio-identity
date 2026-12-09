package com.joutio.identity.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

import java.util.List;

/**
 * Dossier d'un joueur dans la console : le compte (sans date de naissance), l'historique de ses suspensions et de ses
 * droits Premium (du plus ancien au plus récent, notes internes comprises) et ses signalements reçus, du plus récent au
 * plus ancien.
 */
@QueryModel
public record AdminUserDetail(
        AdminUser user,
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
