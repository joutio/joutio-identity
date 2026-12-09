package com.joutio.identity.domain.aggregate;

import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.entity.UserReportEntity;
import com.joutio.identity.domain.event.UserReportEvent;
import com.joutio.identity.domain.exception.UserReportProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportResult;
import com.joutio.identity.domain.model.UserReportRules;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateCreationPolicy;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.modelling.command.CreationPolicy;
import org.axonframework.spring.stereotype.Aggregate;
import org.jmolecules.ddd.types.AggregateRoot;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Les signalements d'un joueur sur un autre ({@link UserReportThreadIdentifier#between}) : un seul ouvert à la fois ;
 * après la décision, un nouveau signalement peut être déposé.
 */
@Aggregate
public class UserReportThreadAggregate implements AggregateRoot<UserReportThreadAggregate, UserReportThreadIdentifier> {

    @AggregateIdentifier
    private UserReportThreadIdentifier threadId;
    private UserIdentifier targetUserId;
    private final Map<UserReportIdentifier, UserReportEntity> reports = new HashMap<>();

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
        requireValidReport(command.reportId(), command.reasons(), command.comment());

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
                command.reportedAt()));
        return new UserReportResult(command.reportId(), true);
    }

    @CommandHandler
    public void handle(UserReportCommand.ResolveUserReportCommand command) {
        UserReportEntity report = requireReport(command.reportId());
        if (!report.isOpen()) {
            return;
        }
        requireNote(command.reportId(), command.note());

        AggregateLifecycle.apply(new UserReportEvent.UserReportReviewedEvent(
                command.threadId(),
                command.reportId(),
                targetUserId,
                command.resolution().status(),
                command.reviewerId(),
                command.note(),
                command.reviewedAt()));
    }

    @EventSourcingHandler
    void on(UserReportEvent.UserReportedEvent event) {
        this.threadId = event.threadId();
        this.targetUserId = event.targetUserId();
        this.reports.put(event.reportId(), new UserReportEntity(event.reportId()));
    }

    @EventSourcingHandler
    void on(UserReportEvent.UserReportReviewedEvent event) {
        reports.get(event.reportId()).review(event.status());
    }

    private Optional<UserReportEntity> openReport() {
        for (UserReportEntity report : reports.values()) {
            if (report.isOpen()) {
                return Optional.of(report);
            }
        }
        return Optional.empty();
    }

    private UserReportEntity requireReport(UserReportIdentifier reportId) {
        UserReportEntity report = reports.get(reportId);
        if (report == null) {
            throw new UserReportProblems.UserReportNotFoundProblem(reportId);
        }
        return report;
    }

    private static void requireNotSelfReport(UserReportCommand.ReportUserCommand command) {
        UserReportRules.selfReportViolation(command.targetUserId(), command.reporterId()).ifPresent(detail -> {
            throw new UserReportProblems.InvalidUserReportProblem(command.reportId(), detail);
        });
    }

    private static void requireValidReport(UserReportIdentifier reportId, Set<UserReportReason> reasons, String comment) {
        UserReportRules.reportViolation(reasons, comment).ifPresent(detail -> {
            throw new UserReportProblems.InvalidUserReportProblem(reportId, detail);
        });
    }

    private static void requireNote(UserReportIdentifier reportId, String note) {
        UserReportRules.noteViolation(note).ifPresent(detail -> {
            throw new UserReportProblems.InvalidUserReportProblem(reportId, detail);
        });
    }
}
