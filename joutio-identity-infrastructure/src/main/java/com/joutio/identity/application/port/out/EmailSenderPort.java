package com.joutio.identity.application.port.out;

import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Duration;
import java.time.Instant;

/**
 * Port sortant d'envoi d'emails transactionnels.
 */
@SecondaryPort
public interface EmailSenderPort {

    /**
     * Envoie un code de connexion OTP.
     *
     * @param email destinataire
     * @param code  code en clair (jamais persisté)
     * @param ttl   durée de validité
     */
    void sendLoginCode(EmailAddress email, String code, Duration ttl);

    /** Code de confirmation pour la suppression définitive du compte. */
    void sendAccountDeletionCode(EmailAddress email, String code, Duration ttl);

    /**
     * Informe un joueur de la suspension de son compte.
     *
     * @param email          destinataire
     * @param reason         motif public
     * @param suspendedUntil échéance ({@code null} = définitive)
     */
    void sendAccountSuspended(EmailAddress email, UserSuspensionReason reason, Instant suspendedUntil);
}
