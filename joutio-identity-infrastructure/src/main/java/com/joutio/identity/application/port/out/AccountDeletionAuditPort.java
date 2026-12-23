package com.joutio.identity.application.port.out;

import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;

/** Audit des suppressions de compte, sans donnée personnelle. */
@SecondaryPort
public interface AccountDeletionAuditPort {

    /** Suppression demandée ; sans effet si elle est déjà enregistrée. */
    void requested(AccountDeletionIdentifier deletionId, UserIdentifier userId, Instant at);

    void completed(AccountDeletionIdentifier deletionId, Instant at);
}
