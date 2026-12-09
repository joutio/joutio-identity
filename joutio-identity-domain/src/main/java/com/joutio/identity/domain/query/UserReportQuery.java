package com.joutio.identity.domain.query;

/** Requêtes des signalements. */
public interface UserReportQuery {

    /** Les compteurs de modération de la console ({@link UserReportStats}). */
    record GetUserReportStatsQuery() implements UserReportQuery {
    }
}
