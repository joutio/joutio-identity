package com.joutio.identity.application.handler.query;

import com.joutio.identity.application.port.out.UserReportRepositoryPort;
import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.AdminUserDetail;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserReport;
import com.joutio.identity.domain.query.UserReportQuery;
import com.joutio.identity.domain.query.UserReportStats;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.List;

/**
 * Lectures de la console ({@code ROLE_ADMIN}). Le pseudonyme et l'avatar se composent dans la console depuis la
 * ressource {@code profile} ; une recherche par pseudonyme passe par player, puis arrive ici en filtre {@code userId}.
 */
@Component
public class UserAdminQueryHandler {

    private final UserRepositoryPort users;
    private final UserReportRepositoryPort reports;
    private final Clock clock;

    public UserAdminQueryHandler(UserRepositoryPort users, UserReportRepositoryPort reports, Clock clock) {
        this.users = users;
        this.reports = reports;
        this.clock = clock;
    }

    @QueryHandler
    public SearchResponse<AdminUser> handle(UserQuery.GetAdminUserPageQuery query) {
        return users.findAdminUsers(query.request());
    }

    @QueryHandler
    public AdminUserDetail handle(UserQuery.GetAdminUserDetailQuery query) {
        AdminUser adminUser = users.findAdminUser(query.userId())
                .orElseThrow(() -> new UserProblems.UserNotFoundProblem(query.userId()));
        User user = users.findById(query.userId())
                .orElseThrow(() -> new UserProblems.UserNotFoundProblem(query.userId()));
        List<UserReport> received = reports.findByTargetUserId(query.userId());
        return new AdminUserDetail(adminUser, user.currentSuspension(), user.currentPremium(),
                user.premiumActive(clock.instant()), user.suspensions(), user.premiums(), received);
    }

    @QueryHandler
    public UserReportStats handle(UserReportQuery.GetUserReportStatsQuery query) {
        return new UserReportStats(reports.countOpen(), users.countReported(), users.countSuspended());
    }
}
