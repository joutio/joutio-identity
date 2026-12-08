package com.joutio.identity.application.handler.query;

import com.joutio.identity.domain.model.UserReportStats;
import com.joutio.identity.domain.model.UserReportStatus;
import com.joutio.identity.domain.port.out.UserReportRepositoryPort;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.UserReportQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Handler Axon des queries de signalements de joueurs.
 */
@Component
public class UserReportQueryHandler {

    private final UserReportRepositoryPort reportRepository;
    private final UserRepositoryPort userRepository;

    public UserReportQueryHandler(UserReportRepositoryPort reportRepository,
                                  UserRepositoryPort userRepository) {
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
    }

    @QueryHandler
    public UserReportStats handle(UserReportQuery.GetUserReportStatsQuery query) {
        return new UserReportStats(
                reportRepository.countByStatus(UserReportStatus.OPEN),
                reportRepository.countDistinctTargetUserIdByStatus(UserReportStatus.OPEN),
                userRepository.countSuspended(Instant.now()));
    }
}
