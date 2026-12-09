package com.joutio.identity.domain.port.out;

import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Réservation atomique d'un email (contrainte unique) : deux inscriptions concurrentes ne peuvent pas aboutir. */
@SecondaryPort
public interface EmailClaimPort {

    /** {@code true} si l'email était libre et est désormais réservé à {@code userId}. */
    boolean claim(EmailAddress email, UserIdentifier userId);

    /** Libère la réservation si elle appartient encore à ce compte ; sans effet sinon. */
    void release(EmailAddress email, UserIdentifier userId);
}
