package com.joutio.identity.application.handler.query;

import com.joutio.identity.application.port.out.UserReportRepositoryPort;
import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.AdminUserDetail;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserReportQuery;
import com.joutio.identity.domain.query.UserReportStats;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserAdminQueryHandlerTest {

    private static final Instant CREATED = Instant.parse("2026-11-01T10:00:00Z");
    private static final UserIdentifier USER = new UserIdentifier("u1");
    private static final EmailAddress EMAIL = new EmailAddress("u1@joutio.test");

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final UserReportRepositoryPort reports = mock(UserReportRepositoryPort.class);
    private final UserAdminQueryHandler handler = new UserAdminQueryHandler(users, reports,
            Clock.fixed(CREATED.plus(Duration.ofDays(1)), ZoneOffset.UTC));

    @Test
    void detail_joinsTheAccountAndItsReceivedReports() {
        AdminUser adminUser = new AdminUser(USER, EMAIL, AccountStatus.ACTIVE, null, CREATED, false,
                0, 0, null);
        User user = User.registered(new UserEvent.UserRegisteredEvent(USER, EMAIL, null, CREATED), 0);
        when(users.findAdminUser(USER)).thenReturn(Optional.of(adminUser));
        when(users.findById(USER)).thenReturn(Optional.of(user));
        when(reports.findByTargetUserId(USER)).thenReturn(List.of());

        AdminUserDetail detail = handler.handle(new UserQuery.GetAdminUserDetailQuery(USER));

        assertThat(detail.user()).isEqualTo(adminUser);
        assertThat(detail.currentSuspension()).isNull();
        assertThat(detail.premium()).isFalse();
        assertThat(detail.reports()).isEmpty();
    }

    @Test
    void detail_servesTheCurrentRightAndWhetherItIsEffectiveNow() {
        AdminUser adminUser = new AdminUser(USER, EMAIL, AccountStatus.ACTIVE, null, CREATED, false,
                0, 0, null);
        UserPremiumIdentifier premiumId = new UserPremiumIdentifier("premium-1");
        User user = User.registered(new UserEvent.UserRegisteredEvent(USER, EMAIL, null, CREATED), 0)
                .apply(new UserEvent.UserPremiumGrantedEvent(USER, premiumId, PremiumSource.MANUAL,
                        CREATED.plus(Duration.ofDays(30)), USER, CREATED), 1);
        when(users.findAdminUser(USER)).thenReturn(Optional.of(adminUser));
        when(users.findById(USER)).thenReturn(Optional.of(user));
        when(reports.findByTargetUserId(USER)).thenReturn(List.of());

        AdminUserDetail detail = handler.handle(new UserQuery.GetAdminUserDetailQuery(USER));

        assertThat(detail.currentPremium()).isNotNull();
        assertThat(detail.currentPremium().premiumId()).isEqualTo(premiumId);
        assertThat(detail.premium()).isTrue();
    }

    @Test
    void stats_countOpenReportsReportedAndSuspendedAccounts() {
        when(reports.countOpen()).thenReturn(3L);
        when(users.countReported()).thenReturn(2L);
        when(users.countSuspended()).thenReturn(1L);

        UserReportStats stats = handler.handle(new UserReportQuery.GetUserReportStatsQuery());

        assertThat(stats).isEqualTo(new UserReportStats(3, 2, 1));
    }
}
