package com.joutio.identity.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

/** Compteurs de modération de la console : signalements ouverts, joueurs signalés, comptes suspendus. */
@QueryModel
public record UserReportStats(long openReports, long reportedUsers, long suspendedUsers) {
}
