package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.UserReportSort;
import com.joutio.identity.domain.model.UserReportSummaryFilter;

public interface UserReportQuery {

    /** File des joueurs signalés de la console → {@code AdminUserPage}. */
    record GetReportedUserPageQuery(
            UserReportSummaryFilter filter,
            UserReportSort sort,
            int page,
            int size
    ) {
    }

    record GetUserReportStatsQuery() {
    }
}
