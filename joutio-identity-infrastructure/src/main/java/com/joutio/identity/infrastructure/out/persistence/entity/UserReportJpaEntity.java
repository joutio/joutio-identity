package com.joutio.identity.infrastructure.out.persistence.entity;

import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/** Un signalement de joueur servi à la console. */
@Getter
@Setter
@Entity
@Table(name = "user_report")
public class UserReportJpaEntity {

    @Id
    @Column(name = "report_id")
    private String reportId;

    @Column(name = "thread_id", nullable = false)
    private String threadId;

    @Column(name = "target_user_id", nullable = false)
    private String targetUserId;

    @Column(name = "reporter_id", nullable = false)
    private String reporterId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_report_reason", joinColumns = @JoinColumn(name = "report_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false)
    private Set<UserReportReason> reasons = new HashSet<>();

    @Column(name = "comment")
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(name = "context", nullable = false)
    private UserReportContext context;

    @Column(name = "game_id")
    private String gameId;

    @Column(name = "target_pseudonym")
    private String targetPseudonym;

    @Column(name = "target_avatar_options")
    private String targetAvatarOptions;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private UserReportStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "reviewed_by")
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "resolution_note")
    private String resolutionNote;
}
