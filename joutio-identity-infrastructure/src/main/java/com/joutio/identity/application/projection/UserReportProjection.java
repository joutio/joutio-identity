package com.joutio.identity.application.projection;

import com.joutio.identity.application.port.out.UserReportRepositoryPort;
import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.event.UserReportEvent;
import com.joutio.identity.domain.exception.UserReportProblems;
import com.joutio.identity.domain.query.UserReport;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Les signalements servis à la console, et les compteurs de signalements du compte signalé. */
@Component
@ProcessingGroup("user-report-projection")
public class UserReportProjection {

    private final UserReportRepositoryPort reports;
    private final UserRepositoryPort users;

    public UserReportProjection(UserReportRepositoryPort reports, UserRepositoryPort users) {
        this.reports = reports;
        this.users = users;
    }

    @EventHandler
    @Transactional
    public void on(UserReportEvent.UserReportedEvent event) {
        reports.save(UserReport.reported(event));
        users.reportReceived(event.targetUserId(), event.reportedAt());
    }

    @EventHandler
    @Transactional
    public void on(UserReportEvent.UserReportReviewedEvent event) {
        UserReport report = reports.findById(event.reportId())
                .orElseThrow(() -> new UserReportProblems.UserReportNotFoundProblem(event.reportId()));
        reports.save(report.reviewed(event));
        users.reportReviewed(event.targetUserId());
    }
}
