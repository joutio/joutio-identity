package com.joutio.identity.domain.command;

import com.joutio.identity.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportResolution;
import com.joutio.identity.domain.model.UserReportSnapshot;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/** Commandes d'un fil de signalements ({@link UserReportThreadIdentifier#between}). */
public sealed interface UserReportCommand {

    UserReportThreadIdentifier threadId();

    /** Signalement ; s'il y en a déjà un ouvert sur le fil, il est rendu sans nouvel événement. */
    record ReportUserCommand(
            @TargetAggregateIdentifier UserReportThreadIdentifier threadId,
            UserReportIdentifier reportId,
            UserIdentifier targetUserId,
            UserIdentifier reporterId,
            Set<UserReportReason> reasons,
            @Nullable String comment,
            UserReportContext context,
            @Nullable GameIdentifier gameId,
            UserReportSnapshot snapshot,
            Instant reportedAt
    ) implements UserReportCommand {
    }

    /** Décision de l'administration ; sans effet sur un signalement déjà tranché. */
    record ResolveUserReportCommand(
            @TargetAggregateIdentifier UserReportThreadIdentifier threadId,
            UserReportIdentifier reportId,
            UserReportResolution resolution,
            UserIdentifier reviewerId,
            @Nullable String note,
            Instant reviewedAt
    ) implements UserReportCommand {
    }
}
