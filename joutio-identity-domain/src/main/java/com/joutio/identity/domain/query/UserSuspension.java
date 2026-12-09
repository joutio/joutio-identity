package com.joutio.identity.domain.query;

import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Une suspension de l'historique du compte (console), avec ses notes internes et ses auteurs. */
@QueryModel
public record UserSuspension(
        UserSuspensionIdentifier suspensionId,
        UserSuspensionReason reason,
        @Nullable String note,
        UserIdentifier suspendedBy,
        Instant suspendedAt,
        @Nullable Instant suspendedUntil,
        @Nullable Instant reinstatedAt,
        @Nullable UserIdentifier reinstatedBy,
        @Nullable SuspensionReinstatementReason reinstatementReason,
        @Nullable String reinstatementNote
) {

    public UserSuspension reinstated(Instant at,
                                     UserIdentifier by,
                                     SuspensionReinstatementReason why,
                                     @Nullable String reinstatementNote) {
        return new UserSuspension(suspensionId, reason, note, suspendedBy, suspendedAt, suspendedUntil, at, by, why,
                reinstatementNote);
    }
}
