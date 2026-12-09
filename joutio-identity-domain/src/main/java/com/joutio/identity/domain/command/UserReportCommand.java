package com.joutio.identity.domain.command;

import com.joutio.identity.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.ReportComment;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.identity.domain.model.UserReportReasons;
import com.joutio.identity.domain.model.UserReportResolution;
import com.joutio.identity.domain.model.UserReportSnapshot;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Commandes d'un fil de signalements ({@link UserReportThreadIdentifier#between}). */
public sealed interface UserReportCommand {

    UserReportThreadIdentifier threadId();

    /** Signalement ; s'il y en a déjà un ouvert sur le fil, il est rendu sans nouvel événement. */
    @Command
    record ReportUserCommand(
            @TargetAggregateIdentifier UserReportThreadIdentifier threadId,
            UserReportIdentifier reportId,
            UserIdentifier targetUserId,
            UserIdentifier reporterId,
            UserReportReasons reasons,
            @Nullable ReportComment comment,
            UserReportContext context,
            @Nullable GameIdentifier gameId,
            UserReportSnapshot snapshot,
            Instant reportedAt
    ) implements UserReportCommand {
    }

    /** Décision de l'administration ; sans effet sur un signalement déjà tranché. */
    @Command
    record ResolveUserReportCommand(
            @TargetAggregateIdentifier UserReportThreadIdentifier threadId,
            UserReportIdentifier reportId,
            UserReportResolution resolution,
            UserIdentifier reviewerId,
            @Nullable ModerationNote note,
            Instant reviewedAt
    ) implements UserReportCommand {
    }
}
