package com.joutio.identity.infrastructure.out.persistence.mapper;

import org.jspecify.annotations.Nullable;
import com.joutio.identity.domain.model.UserReportReasons;
import com.joutio.identity.domain.model.ReportComment;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.identity.domain.query.UserReport;
import com.joutio.identity.infrastructure.out.persistence.entity.UserReportJpaEntity;

import java.util.HashSet;

/** {@link UserReport} ↔ ligne {@code user_report}. */
public final class UserReportJpaEntityMapper {

    private UserReportJpaEntityMapper() {
    }

    public static UserReport toDomain(UserReportJpaEntity entity) {
        GameIdentifier gameId = null;
        if (entity.getGameId() != null) {
            gameId = new GameIdentifier(entity.getGameId());
        }
        UserIdentifier reviewedBy = null;
        if (entity.getReviewedBy() != null) {
            reviewedBy = new UserIdentifier(entity.getReviewedBy());
        }
        return UserReport.builder()
                .reportId(new UserReportIdentifier(entity.getReportId()))
                .threadId(new UserReportThreadIdentifier(entity.getThreadId()))
                .targetUserId(new UserIdentifier(entity.getTargetUserId()))
                .reporterId(new UserIdentifier(entity.getReporterId()))
                .reasons(new UserReportReasons(entity.getReasons()))
                .comment(comment(entity.getComment()))
                .context(entity.getContext())
                .gameId(gameId)
                .snapshot(new UserReportSnapshot(entity.getTargetPseudonym(), entity.getTargetAvatarOptions()))
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .reviewedBy(reviewedBy)
                .reviewedAt(entity.getReviewedAt())
                .resolutionNote(note(entity.getResolutionNote()))
                .build();
    }

    public static UserReportJpaEntity toEntity(UserReport report) {
        UserReportJpaEntity entity = new UserReportJpaEntity();
        entity.setReportId(report.reportId().value());
        entity.setThreadId(report.threadId().value());
        entity.setTargetUserId(report.targetUserId().value());
        entity.setReporterId(report.reporterId().value());
        entity.setReasons(new HashSet<>(report.reasons().values()));
        if (report.comment() != null) {
            entity.setComment(report.comment().value());
        }
        entity.setContext(report.context());
        if (report.gameId() != null) {
            entity.setGameId(report.gameId().value());
        }
        entity.setTargetPseudonym(report.snapshot().pseudonym());
        entity.setTargetAvatarOptions(report.snapshot().avatarOptions());
        entity.setStatus(report.status());
        entity.setCreatedAt(report.createdAt());
        if (report.reviewedBy() != null) {
            entity.setReviewedBy(report.reviewedBy().value());
        }
        entity.setReviewedAt(report.reviewedAt());
        if (report.resolutionNote() != null) {
            entity.setResolutionNote(report.resolutionNote().value());
        }
        return entity;
    }

    private static @Nullable ReportComment comment(@Nullable String value) {
        if (value == null) {
            return null;
        }
        return new ReportComment(value);
    }

    private static @Nullable ModerationNote note(@Nullable String value) {
        if (value == null) {
            return null;
        }
        return new ModerationNote(value);
    }
}
