package com.joutio.identity.application.aggregate;

import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.event.UserReportEvent;
import com.joutio.identity.domain.exception.UserReportProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportReasons;
import com.joutio.identity.domain.model.UserReportResolution;
import com.joutio.identity.domain.model.UserReportResult;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.identity.domain.model.UserReportStatus;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class UserReportThreadAggregateTest {

    private static final UserIdentifier TARGET = new UserIdentifier("target-1");
    private static final UserIdentifier REPORTER = new UserIdentifier("reporter-1");
    private static final UserIdentifier ADMIN = new UserIdentifier("admin-1");
    private static final UserReportThreadIdentifier THREAD = UserReportThreadIdentifier.between(TARGET, REPORTER);
    private static final UserReportIdentifier REPORT_1 = new UserReportIdentifier("report-1");
    private static final UserReportIdentifier REPORT_2 = new UserReportIdentifier("report-2");
    private static final UserReportSnapshot SNAPSHOT = new UserReportSnapshot("Target");
    private static final UserReportReasons REASONS = new UserReportReasons(Set.of(UserReportReason.SPAM));
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private final AggregateTestFixture<UserReportThreadAggregate> fixture =
            new AggregateTestFixture<>(UserReportThreadAggregate.class);

    @Test
    void report_opensAReport() {
        fixture.givenCurrentTime(NOW)
                .when(report(REPORT_1, REPORTER))
                .expectEvents(reported(REPORT_1))
                .expectResultMessagePayload(new UserReportResult(REPORT_1, true));
    }

    @Test
    void report_whileOneIsOpen_returnsTheOpenOne() {
        fixture.givenCurrentTime(NOW).andGiven(reported(REPORT_1))
                .when(report(REPORT_2, REPORTER))
                .expectNoEvents()
                .expectResultMessagePayload(new UserReportResult(REPORT_1, false));
    }

    @Test
    void resolve_closesTheReport() {
        fixture.givenCurrentTime(NOW).andGiven(reported(REPORT_1))
                .when(new UserReportCommand.ResolveUserReportCommand(THREAD, REPORT_1, UserReportResolution.DISMISSED,
                        ADMIN, null))
                .expectEvents(new UserReportEvent.UserReportReviewedEvent(THREAD, REPORT_1, TARGET,
                        UserReportStatus.DISMISSED, ADMIN, null, NOW));
    }

    @Test
    void resolve_anUnknownReport_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(reported(REPORT_1))
                .when(new UserReportCommand.ResolveUserReportCommand(THREAD, REPORT_2, UserReportResolution.RESOLVED,
                        ADMIN, null))
                .expectException(UserReportProblems.UserReportNotFoundProblem.class);
    }

    @Test
    void report_afterResolution_opensANewReport() {
        fixture.givenCurrentTime(NOW).andGiven(reported(REPORT_1), new UserReportEvent.UserReportReviewedEvent(THREAD, REPORT_1, TARGET,
                        UserReportStatus.RESOLVED, ADMIN, null, NOW))
                .when(report(REPORT_2, REPORTER))
                .expectEvents(reported(REPORT_2));
    }

    @Test
    void report_self_isRejected() {
        fixture.givenCurrentTime(NOW)
                .when(report(REPORT_1, TARGET))
                .expectException(UserReportProblems.InvalidUserReportProblem.class);
    }

    @Test
    void threadId_isStableAndOriented() {
        assertEquals(THREAD, UserReportThreadIdentifier.between(TARGET, REPORTER));
        assertNotEquals(THREAD, UserReportThreadIdentifier.between(REPORTER, TARGET));
    }

    private static UserReportCommand.ReportUserCommand report(UserReportIdentifier reportId, UserIdentifier reporter) {
        return new UserReportCommand.ReportUserCommand(THREAD, reportId, TARGET, reporter,
                REASONS, null, UserReportContext.PROFILE, null, SNAPSHOT);
    }

    private static UserReportEvent.UserReportedEvent reported(UserReportIdentifier reportId) {
        return new UserReportEvent.UserReportedEvent(THREAD, reportId, TARGET, REPORTER,
                REASONS, null, UserReportContext.PROFILE, null, SNAPSHOT, NOW);
    }
}
