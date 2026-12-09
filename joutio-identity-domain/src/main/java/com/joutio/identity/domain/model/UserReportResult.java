package com.joutio.identity.domain.model;

import com.joutio.identity.domain.identifier.UserReportIdentifier;

/**
 * Résultat idempotent du dépôt d'un signalement.
 *
 * @param reportId le signalement ouvert du fil (nouveau ou déjà existant)
 * @param created  vrai si un nouvel événement a été émis
 */
public record UserReportResult(UserReportIdentifier reportId, boolean created) {
}
