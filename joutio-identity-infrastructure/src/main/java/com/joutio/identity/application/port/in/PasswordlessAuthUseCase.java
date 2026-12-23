package com.joutio.identity.application.port.in;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/**
 * Port entrant - Authentification sans mot de passe par code à usage unique (OTP email).
 */
@PrimaryPort
public interface PasswordlessAuthUseCase {

    /**
     * Demande l'envoi d'un code de connexion. Ne révèle jamais l'existence du compte :
     * l'appel réussit toujours, un email n'est envoyé que pour les comptes éligibles.
     *
     * @param email email de l'utilisateur
     */
    void requestCode(String email);

    /**
     * Vérifie le code et retourne l'utilisateur authentifié (créé au premier login) ; la connexion qui suit
     * ({@code SignInUseCase}) le refuse s'il est suspendu.
     *
     * @param email email de l'utilisateur
     * @param code  code reçu par email
     * @return l'utilisateur authentifié
     */
    AuthenticatedUser verifyCode(String email, String code);

    record AuthenticatedUser(UserIdentifier userId, EmailAddress email) {
    }
}
