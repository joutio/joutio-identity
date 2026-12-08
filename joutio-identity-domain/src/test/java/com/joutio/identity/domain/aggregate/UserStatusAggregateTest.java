package com.joutio.identity.domain.aggregate;

import com.joutio.identity.domain.command.UserStatusCommand.DeleteUserStatusCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserPremiumCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserReinstatementCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserRegistrationCommand;
import com.joutio.identity.domain.command.UserStatusCommand.RecordUserSuspensionCommand;
import com.joutio.identity.domain.event.UserStatusEvent.UserStatusChangedEvent;
import com.joutio.identity.domain.event.UserStatusEvent.UserStatusDeletedEvent;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserStatus;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

class UserStatusAggregateTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant UNTIL = Instant.parse("2026-12-10T10:00:00Z");

    private AggregateTestFixture<UserStatusAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(UserStatusAggregate.class);
    }

    @Test
    void registration_createsAnActiveStatusOnce() {
        UserStatusChangedEvent registered = new UserStatusChangedEvent("u1", UserStatus.registered("u1"), 0, AT);
        fixture.givenNoPriorActivity()
                .when(RecordUserRegistrationCommand.of("u1", 0, AT))
                .expectEvents(registered);
        fixture.given(registered)
                .when(RecordUserRegistrationCommand.of("u1", 0, AT))
                .expectNoEvents();
    }

    @Test
    void suspension_carriesTheWholeStatusAtTheNextVersion() {
        fixture.given(new UserStatusChangedEvent("u1", UserStatus.registered("u1"), 0, AT))
                .when(RecordUserSuspensionCommand.of("u1", UNTIL, 3, AT))
                .expectEvents(new UserStatusChangedEvent("u1",
                        new UserStatus("u1", AccountStatus.SUSPENDED, UNTIL, false, null, 1), 3, AT));
    }

    @Test
    void aSourceAlreadyApplied_changesNothing() {
        fixture.given(new UserStatusChangedEvent("u1", UserStatus.registered("u1"), 0, AT),
                        new UserStatusChangedEvent("u1",
                                new UserStatus("u1", AccountStatus.SUSPENDED, UNTIL, false, null, 1), 3, AT))
                .when(RecordUserReinstatementCommand.of("u1", 3, AT))
                .expectNoEvents();
    }

    @Test
    void reinstatement_keepsThePremium() {
        fixture.given(new UserStatusChangedEvent("u1",
                        new UserStatus("u1", AccountStatus.SUSPENDED, null, true, UNTIL, 4), 6, AT))
                .when(RecordUserReinstatementCommand.of("u1", 7, AT))
                .expectEvents(new UserStatusChangedEvent("u1",
                        new UserStatus("u1", AccountStatus.ACTIVE, null, true, UNTIL, 1), 7, AT));
    }

    @Test
    void premium_grantedThenRevoked() {
        UserStatusChangedEvent granted = new UserStatusChangedEvent("u1",
                new UserStatus("u1", AccountStatus.ACTIVE, null, true, UNTIL, 0), 2, AT);
        fixture.givenNoPriorActivity()
                .when(RecordUserPremiumCommand.of("u1", true, UNTIL, 2, AT))
                .expectEvents(granted);
        fixture.given(granted)
                .when(RecordUserPremiumCommand.of("u1", false, UNTIL, 3, AT))
                .expectEvents(new UserStatusChangedEvent("u1", UserStatus.registered("u1").at(1), 3, AT));
    }

    @Test
    void deletion_removesTheStatus() {
        fixture.given(new UserStatusChangedEvent("u1", UserStatus.registered("u1"), 0, AT))
                .when(DeleteUserStatusCommand.of("u1", AT))
                .expectEvents(new UserStatusDeletedEvent("u1", AT))
                .expectMarkedDeleted();
    }
}
