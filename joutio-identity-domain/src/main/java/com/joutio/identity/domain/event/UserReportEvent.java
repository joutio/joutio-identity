package com.joutio.identity.domain.event;

import com.joutio.identity.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.ReportComment;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.identity.domain.model.UserReportReasons;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.identity.domain.model.UserReportStatus;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Les faits d'un fil de signalements ({@code UserReportThreadAggregate}). */
public sealed interface UserReportEvent extends DomainEvent {

    UserReportThreadIdentifier threadId();

    /** Un joueur en signale un autre. {@code gameId} : la partie, pour un signalement déposé en jeu. */
    record UserReportedEvent(
            UserReportThreadIdentifier threadId,
            UserReportIdentifier reportId,
            UserIdentifier targetUserId,
            UserIdentifier reporterId,
            UserReportReasons reasons,
            @Nullable ReportComment comment,
            UserReportContext context,
            @Nullable GameIdentifier gameId,
            UserReportSnapshot snapshot,
            Instant reportedAt
    ) implements UserReportEvent {
    }

    /** L'administration a tranché le signalement ({@code RESOLVED} ou {@code DISMISSED}). */
    record UserReportReviewedEvent(
            UserReportThreadIdentifier threadId,
            UserReportIdentifier reportId,
            UserIdentifier targetUserId,
            UserReportStatus status,
            UserIdentifier reviewerId,
            @Nullable ModerationNote note,
            Instant reviewedAt
    ) implements UserReportEvent {
    }
}
