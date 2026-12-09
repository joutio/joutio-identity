package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Un compte dans le catalogue de la console, avec ses compteurs de signalements. Le pseudonyme et l'avatar viennent de
 * la ressource {@code profile}.
 *
 * @param protectedAccount compte système : ni suspendable, ni supprimable
 */
@QueryModel
public record AdminUser(
        UserIdentifier userId,
        EmailAddress email,
        AccountStatus status,
        @Nullable Instant suspendedUntil,
        Instant createdAt,
        boolean protectedAccount,
        int openReports,
        int totalReports,
        @Nullable Instant lastReportedAt
) {
}
