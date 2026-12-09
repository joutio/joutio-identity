package com.joutio.identity.domain.port.out;

import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.AccountDeletionCode;

import java.util.Optional;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Codes OTP de confirmation d'une suppression de compte, un par email. */
@SecondaryPort
public interface AccountDeletionCodeRepositoryPort {

    void save(AccountDeletionCode code);

    Optional<AccountDeletionCode> findByEmail(EmailAddress email);

    void deleteByEmail(EmailAddress email);
}
