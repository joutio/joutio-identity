package com.joutio.identity.domain.query;

import com.joutio.identity.domain.event.UserReportEvent;
import com.joutio.identity.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.identity.domain.model.UserReportStatus;
import lombok.Builder;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/** Un signalement de joueur, vu par la console, construit par {@code UserReportProjection}. */
@QueryModel
@Builder(toBuilder = true)
public record UserReport(
        UserReportIdentifier reportId,
        UserReportThreadIdentifier threadId,
        UserIdentifier targetUserId,
        UserIdentifier reporterId,
        Set<UserReportReason> reasons,
        @Nullable String comment,
        UserReportContext context,
        @Nullable GameIdentifier gameId,
        UserReportSnapshot snapshot,
        UserReportStatus status,
        Instant createdAt,
        @Nullable UserIdentifier reviewedBy,
        @Nullable Instant reviewedAt,
        @Nullable String resolutionNote
) {

    public UserReport {
        reasons = Set.copyOf(reasons);
    }

    public static UserReport reported(UserReportEvent.UserReportedEvent event) {
        return UserReport.builder()
                .reportId(event.reportId())
                .threadId(event.threadId())
                .targetUserId(event.targetUserId())
                .reporterId(event.reporterId())
                .reasons(event.reasons())
                .comment(event.comment())
                .context(event.context())
                .gameId(event.gameId())
                .snapshot(event.snapshot())
                .status(UserReportStatus.OPEN)
                .createdAt(event.reportedAt())
                .build();
    }

    public UserReport reviewed(UserReportEvent.UserReportReviewedEvent event) {
        return toBuilder()
                .status(event.status())
                .reviewedBy(event.reviewerId())
                .reviewedAt(event.reviewedAt())
                .resolutionNote(event.note())
                .build();
    }
}
