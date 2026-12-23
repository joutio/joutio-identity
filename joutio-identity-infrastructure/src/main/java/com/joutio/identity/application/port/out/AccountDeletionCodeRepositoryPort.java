package com.joutio.identity.application.port.out;

import com.joutio.identity.domain.model.AccountDeletionCode;
import com.joutio.identity.domain.model.EmailAddress;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;

/** Codes OTP de confirmation d'une suppression de compte, un par email. */
@SecondaryPort
public interface AccountDeletionCodeRepositoryPort {

    void save(AccountDeletionCode code);

    Optional<AccountDeletionCode> findByEmail(EmailAddress email);

    void deleteByEmail(EmailAddress email);
}
