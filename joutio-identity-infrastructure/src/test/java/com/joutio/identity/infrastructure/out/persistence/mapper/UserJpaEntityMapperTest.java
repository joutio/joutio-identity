package com.joutio.identity.infrastructure.out.persistence.mapper;

import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserPremium;
import com.joutio.identity.domain.query.UserSuspension;
import com.joutio.identity.infrastructure.out.persistence.entity.UserJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.entity.UserSuspensionJpaEntity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class UserJpaEntityMapperTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final UserIdentifier ADMIN = new UserIdentifier("admin-1");

    private final UserSuspension past = new UserSuspension(new UserSuspensionIdentifier("s1"),
            UserSuspensionReason.SPAM, new ModerationNote("first"), ADMIN, AT, AT.plusSeconds(60), AT.plusSeconds(60), ADMIN,
            SuspensionReinstatementReason.EXPIRED, new ModerationNote("expired"));
    private final UserSuspension current = new UserSuspension(new UserSuspensionIdentifier("s2"),
            UserSuspensionReason.HARASSMENT, new ModerationNote("second"), ADMIN, AT.plusSeconds(120), AT.plusSeconds(3600), null, null,
            null, null);
    private final UserPremium premium = new UserPremium(new UserPremiumIdentifier("p1"), PremiumSource.MANUAL, null,
            ADMIN, AT, null, null, null);

    @Test
    void roundTrip_keepsTheHistoriesInOrderAndTheReportCounters() {
        User user = user(List.of(past, current));
        UserJpaEntity entity = new UserJpaEntity();
        entity.setOpenReports(2);

        UserJpaEntityMapper.write(user, entity);

        assertThat(UserJpaEntityMapper.toDomain(entity)).isEqualTo(user);
        assertThat(entity.getOpenReports()).isEqualTo(2);
        assertThat(entity.getSuspendedUntil()).isEqualTo(AT.plusSeconds(3600));
    }

    @Test
    void write_updatesAnExistingHistoryRowInPlace() {
        UserJpaEntity entity = new UserJpaEntity();
        UserJpaEntityMapper.write(user(List.of(current)), entity);
        UserSuspensionJpaEntity row = entity.getSuspensions().iterator().next();

        UserSuspension reinstated = current.reinstated(AT.plusSeconds(600), ADMIN,
                SuspensionReinstatementReason.MANUAL, null);
        UserJpaEntityMapper.write(user(List.of(reinstated)), entity);

        assertThat(entity.getSuspensions()).singleElement().isSameAs(row);
        assertThat(row.getReinstatedAt()).isEqualTo(AT.plusSeconds(600));
    }

    private User user(List<UserSuspension> suspensions) {
        return User.builder()
                .userId(new UserIdentifier("u1"))
                .email(new EmailAddress("u1@joutio.test"))
                .linkedSocialAccounts(Set.of(SocialProvider.GOOGLE))
                .createdAt(AT)
                .status(AccountStatus.SUSPENDED)
                .suspensions(suspensions)
                .premiums(List.of(premium))
                .birthDate(LocalDate.of(2000, 1, 1))
                .termsVersion(new TermsVersion("2026-11"))
                .termsAcceptedAt(AT)
                .version(7)
                .build();
    }
}
