package com.joutio.identity.application.handler.query;

import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AdminUserFilter;
import com.joutio.identity.domain.model.AdminUserPage;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserReportCount;
import com.joutio.identity.domain.model.UserReportSort;
import com.joutio.identity.domain.model.UserReportStatus;
import com.joutio.identity.domain.model.UserReportSummary;
import com.joutio.identity.domain.model.UserReportSummaryFilter;
import com.joutio.identity.domain.model.UserReportSummaryPage;
import com.joutio.identity.domain.port.out.UserReportRepositoryPort;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserReportQuery;
import com.joutio.microservice.core.domain.model.search.FilterOperator;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserAdminQueryHandlerTest {

    private static final Instant CREATED = Instant.parse("2026-11-01T10:00:00Z");
    private static final Instant REPORTED = Instant.parse("2026-12-01T10:00:00Z");

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final UserReportRepositoryPort reports = mock(UserReportRepositoryPort.class);
    private final UserAdminQueryHandler handler = new UserAdminQueryHandler(users, reports);

    @Test
    void reported_users_join_the_accounts_and_skip_unknown_ones() {
        when(reports.findSummaryPage(any(), any(), any(Integer.class), any(Integer.class)))
                .thenReturn(new UserReportSummaryPage(List.of(
                        new UserReportSummary("u1", 2, 3, REPORTED),
                        new UserReportSummary("gone", 1, 1, REPORTED)), 2));
        when(users.findAllByIds(List.of("u1", "gone"))).thenReturn(List.of(user("u1")));

        AdminUserPage page = handler.handle(new UserReportQuery.GetReportedUserPageQuery(
                new UserReportSummaryFilter(UserReportStatus.OPEN, null), UserReportSort.RECENT_REPORT, 0, 20));

        assertThat(page.content()).singleElement().satisfies(row -> {
            assertThat(row.email()).isEqualTo("u1@joutio.test");
            assertThat(row.openReportCount()).isEqualTo(2);
            assertThat(row.lastReportedAt()).isEqualTo(REPORTED);
        });
        assertThat(page.totalElements()).isEqualTo(2);
    }

    @Test
    void catalogue_searches_by_email_and_adds_the_report_counts() {
        when(users.findAll(any())).thenReturn(new SearchResponse<>(List.of(user("u1")), 0, 20, 1, 1, List.of(),
                true, true, false));
        when(reports.findCountsByTargetUserIds(List.of("u1")))
                .thenReturn(List.of(new UserReportCount("u1", 1, 4, REPORTED)));

        AdminUserPage page = handler.handle(new UserQuery.GetAdminUserPageQuery(
                new AdminUserFilter("U1@Joutio", null, AccountStatus.ACTIVE, false), 0, 20));

        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(users).findAll(request.capture());
        assertThat(request.getValue().filters()).anySatisfy(filter -> {
            assertThat(filter.property()).isEqualTo("email");
            assertThat(filter.operator()).isEqualTo(FilterOperator.CONTAINS);
            assertThat(filter.value()).isEqualTo("u1@joutio");
        });
        assertThat(page.content()).singleElement().satisfies(row -> assertThat(row.totalReportCount()).isEqualTo(4));
    }

    @Test
    void catalogue_of_an_empty_pseudonym_search_is_empty() {
        AdminUserPage page = handler.handle(new UserQuery.GetAdminUserPageQuery(
                new AdminUserFilter(null, List.of(), null, false), 0, 20));

        assertThat(page.content()).isEmpty();
        verifyNoInteractions(users, reports);
    }

    private static User user(String userId) {
        return new User(userId, userId + "@joutio.test", Set.of(), CREATED);
    }
}
