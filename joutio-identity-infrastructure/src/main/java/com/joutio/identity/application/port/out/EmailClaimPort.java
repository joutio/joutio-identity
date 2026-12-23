package com.joutio.identity.application.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.microservice.core.application.port.AggregatePort;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Réservation atomique d'un email (contrainte unique) : deux inscriptions concurrentes ne peuvent pas aboutir. Reçue par
 * le handler d'inscription de {@code UserAggregate} ; la réservation suit la transaction de la commande.
 */
@SecondaryPort
@AggregatePort
public interface EmailClaimPort {

    /** {@code true} si l'email était libre et est désormais réservé à {@code userId}. */
    boolean claim(EmailAddress email, UserIdentifier userId);

    /** Libère la réservation si elle appartient encore à ce compte ; sans effet sinon. */
    void release(EmailAddress email, UserIdentifier userId);
}
