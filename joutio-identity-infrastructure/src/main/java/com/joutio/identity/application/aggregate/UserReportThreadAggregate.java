package com.joutio.identity.application.aggregate;

import com.joutio.identity.application.entity.UserReportEntity;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.event.UserReportEvent;
import com.joutio.identity.domain.exception.UserReportProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportResult;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventhandling.GenericEventMessage;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateCreationPolicy;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.modelling.command.CreationPolicy;
import org.axonframework.spring.stereotype.Aggregate;
import org.jmolecules.ddd.types.AggregateRoot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Les signalements d'un joueur sur un autre ({@link UserReportThreadIdentifier#between}) : un seul ouvert à la fois ;
 * après la décision, un nouveau signalement peut être déposé.
 */
@Aggregate
public class UserReportThreadAggregate implements AggregateRoot<UserReportThreadAggregate, UserReportThreadIdentifier> {

    @AggregateIdentifier
    private UserReportThreadIdentifier threadId;
    private UserIdentifier targetUserId;
    private final List<UserReportEntity> reports = new ArrayList<>();

    protected UserReportThreadAggregate() {
    }

    @Override
    public UserReportThreadIdentifier getId() {
        return threadId;
    }

    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public UserReportResult handle(UserReportCommand.ReportUserCommand command) {
        Optional<UserReportEntity> open = openReport();
        if (open.isPresent()) {
            return new UserReportResult(open.get().getId(), false);
        }
        requireNotSelfReport(command);

        AggregateLifecycle.apply(new UserReportEvent.UserReportedEvent(
                command.threadId(),
                command.reportId(),
                command.targetUserId(),
                command.reporterId(),
                command.reasons(),
                command.comment(),
                command.context(),
                command.gameId(),
                command.snapshot(),
                GenericEventMessage.clock.instant()));
        return new UserReportResult(command.reportId(), true);
    }

    @CommandHandler
    public void handle(UserReportCommand.ResolveUserReportCommand command) {
        UserReportEntity report = requireReport(command.reportId());
        if (!report.isOpen()) {
            return;
        }

        AggregateLifecycle.apply(new UserReportEvent.UserReportReviewedEvent(
                command.threadId(),
                command.reportId(),
                targetUserId,
                command.resolution().status(),
                command.reviewerId(),
                command.note(),
                GenericEventMessage.clock.instant()));
    }

    @EventSourcingHandler
    void on(UserReportEvent.UserReportedEvent event) {
        this.threadId = event.threadId();
        this.targetUserId = event.targetUserId();
        this.reports.add(new UserReportEntity(event.reportId()));
    }

    @EventSourcingHandler
    void on(UserReportEvent.UserReportReviewedEvent event) {
        requireReport(event.reportId()).review(event.status());
    }

    private Optional<UserReportEntity> openReport() {
        for (UserReportEntity report : reports) {
            if (report.isOpen()) {
                return Optional.of(report);
            }
        }
        return Optional.empty();
    }

    private UserReportEntity requireReport(UserReportIdentifier reportId) {
        for (UserReportEntity report : reports) {
            if (report.getId().equals(reportId)) {
                return report;
            }
        }
        throw new UserReportProblems.UserReportNotFoundProblem(reportId);
    }

    private static void requireNotSelfReport(UserReportCommand.ReportUserCommand command) {
        if (command.targetUserId().equals(command.reporterId())) {
            throw new UserReportProblems.InvalidUserReportProblem("A player cannot report themselves");
        }
    }
}
