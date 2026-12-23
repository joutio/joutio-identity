package com.joutio.identity.application.port.out;

import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.SignIn;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.Optional;

/** Port sortant - Les connexions en cours ({@link SignIn}), le temps de leurs actions requises. */
@SecondaryPort
public interface SignInRepositoryPort {

    /** Crée ou remplace la connexion. */
    void save(SignIn signIn);

    Optional<SignIn> findById(SignInIdentifier signInId);

    void deleteById(SignInIdentifier signInId);

    /** Les connexions du compte (suppression du compte). */
    void deleteByUserId(UserIdentifier userId);

    /** Les connexions expirées avant {@code now}. */
    void deleteExpiredBefore(Instant now);
}
