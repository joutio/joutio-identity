package com.joutio.identity.application.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Accès persistés d'un compte : sessions {@code AUTH_TX} et autorisations OAuth2 (codes, jetons, consentements). */
@SecondaryPort
public interface AccessRevocationPort {

    void revokeAll(UserIdentifier userId);
}
