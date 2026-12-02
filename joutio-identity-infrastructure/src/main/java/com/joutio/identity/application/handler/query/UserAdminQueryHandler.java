package com.joutio.identity.application.handler.query;

import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.model.AdminUserDetailResponse;
import com.joutio.identity.domain.model.AdminUserFilter;
import com.joutio.identity.domain.model.AdminUserPage;
import com.joutio.identity.domain.model.AdminUserResponse;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserReportCount;
import com.joutio.identity.domain.model.UserReportSummary;
import com.joutio.identity.domain.model.UserReportSummaryPage;
import com.joutio.identity.domain.port.out.UserReportRepositoryPort;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserReportQuery;
import com.joutio.microservice.core.domain.model.search.FilterOperator;
import com.joutio.microservice.core.domain.model.search.SortDirection;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Lectures de la console ({@code ROLE_ADMIN}, avenant du 2026-12-02 de l'ADR 0002) : identity joint ses comptes et
 * ses signalements et sert chaque lecture d'une seule requête. Le pseudonyme et l'avatar se composent dans la console
 * depuis la ressource {@code profile} ; une recherche par pseudonyme passe par player, puis arrive ici en ids.
 */
@Component
public class UserAdminQueryHandler {

    private static final Pattern UUID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final UserRepositoryPort users;
    private final UserReportRepositoryPort reports;

    public UserAdminQueryHandler(UserRepositoryPort users, UserReportRepositoryPort reports) {
        this.users = users;
        this.reports = reports;
    }

    @QueryHandler
    public AdminUserPage handle(UserReportQuery.GetReportedUserPageQuery query) {
        UserReportSummaryPage page = reports.findSummaryPage(query.filter(), query.sort(), query.page(),
                query.size());
        Map<String, User> byId = users.findAllByIds(page.content().stream()
                        .map(UserReportSummary::targetUserId).toList()).stream()
                .collect(Collectors.toMap(User::userId, Function.identity(), (first, _) -> first));
        Instant now = Instant.now();
        List<AdminUserResponse> content = page.content().stream()
                .map(summary -> {
                    User user = byId.get(summary.targetUserId());
                    return user == null ? null : AdminUserResponse.of(user, new UserReportCount(
                            summary.targetUserId(), summary.openCount(), summary.totalCount(),
                            summary.lastReportedAt()), now);
                })
                .filter(Objects::nonNull)
                .toList();
        return AdminUserPage.of(content, query.page(), query.size(), page.totalElements());
    }

    @QueryHandler
    public AdminUserPage handle(UserQuery.GetAdminUserPageQuery query) {
        AdminUserFilter filter = query.filter();
        if (filter.userIds() != null && filter.userIds().isEmpty()) {
            return AdminUserPage.of(List.of(), query.page(), query.size(), 0);
        }
        SearchResponse<User> page = users.findAll(new SearchRequest(
                filters(filter),
                List.of(new SortRequest("createdAt", SortDirection.DESC), new SortRequest("userId", SortDirection.ASC)),
                new PageRequest(query.page(), query.size())));
        List<String> ids = page.content().stream().map(User::userId).toList();
        Map<String, UserReportCount> counts = ids.isEmpty() ? Map.of() : reports.findCountsByTargetUserIds(ids)
                .stream()
                .collect(Collectors.toMap(UserReportCount::targetUserId, Function.identity(), (first, _) -> first));
        Instant now = Instant.now();
        return AdminUserPage.of(page.content().stream()
                        .map(user -> AdminUserResponse.of(user, counts.get(user.userId()), now))
                        .toList(),
                query.page(), query.size(), page.totalElements());
    }

    @QueryHandler
    public AdminUserDetailResponse handle(UserQuery.GetAdminUserDetailQuery query) {
        User user = users.findById(query.userId())
                .orElseThrow(() -> new UserProblems.UserNotFoundProblem(query.userId()));
        return AdminUserDetailResponse.of(user, reports.findByTargetUserId(query.userId()), Instant.now());
    }

    private static List<FilterRequest> filters(AdminUserFilter filter) {
        List<FilterRequest> filters = new ArrayList<>();
        String term = filter.term() == null || filter.term().isBlank() ? null : filter.term().trim();
        if (term != null && UUID.matcher(term).matches()) {
            filters.add(new FilterRequest("userId", FilterOperator.EQUALS, term, null, null));
        } else if (term != null) {
            filters.add(new FilterRequest("email", FilterOperator.CONTAINS, term.toLowerCase(Locale.ROOT), null,
                    null));
        }
        if (filter.userIds() != null) {
            filters.add(new FilterRequest("userId", FilterOperator.IN, null, null,
                    new ArrayList<>(filter.userIds())));
        }
        if (filter.status() != null) {
            filters.add(new FilterRequest("status", FilterOperator.EQUALS, filter.status().name(), null, null));
        }
        if (filter.reportedOnly()) {
            filters.add(new FilterRequest("reported", FilterOperator.EQUALS, true, null, null));
        }
        return filters;
    }
}
