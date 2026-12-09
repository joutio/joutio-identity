package com.joutio.identity.domain.port.out;

import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;

import java.time.Instant;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Audit des suppressions de compte, sans donnée personnelle. */
@SecondaryPort
public interface AccountDeletionAuditPort {

    /** Suppression demandée ; sans effet si elle est déjà enregistrée. */
    void requested(AccountDeletionIdentifier deletionId, UserIdentifier userId, Instant at);

    void completed(AccountDeletionIdentifier deletionId, Instant at);
}
