package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Filtres du catalogue des comptes de la console.
 *
 * @param term         id exact (UUID) ou fragment d'e-mail (présence de {@code @}) ; {@code null} = tous
 * @param userIds      comptes retenus, par exemple ceux d'une recherche par pseudonyme chez player ;
 *                     {@code null} = tous, vide = aucun
 * @param status       statut du compte ; {@code null} = tous
 * @param reportedOnly comptes ayant au moins un signalement
 */
public record AdminUserFilter(
        @Nullable String term,
        @Nullable List<String> userIds,
        @Nullable AccountStatus status,
        boolean reportedOnly
) {
}
