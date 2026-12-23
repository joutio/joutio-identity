package com.joutio.identity.infrastructure.out.persistence.adapter;

import com.joutio.identity.application.port.out.AccountDeletionCodeRepositoryPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountDeletionCode;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.infrastructure.out.persistence.entity.AccountDeletionCodeJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.repository.AccountDeletionCodeJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@SecondaryAdapter
public class AccountDeletionCodeRepositoryAdapter implements AccountDeletionCodeRepositoryPort {

    private final AccountDeletionCodeJpaRepository codes;

    public AccountDeletionCodeRepositoryAdapter(AccountDeletionCodeJpaRepository codes) {
        this.codes = codes;
    }

    @Override
    public void save(AccountDeletionCode code) {
        AccountDeletionCodeJpaEntity entity = new AccountDeletionCodeJpaEntity();
        entity.setEmail(code.email().value());
        entity.setUserId(code.userId().value());
        entity.setCodeHash(code.codeHash());
        entity.setAttempts(code.attempts());
        entity.setExpiresAt(code.expiresAt());
        entity.setCreatedAt(code.createdAt());
        entity.setConsumedAt(code.consumedAt());
        codes.save(entity);
    }

    @Override
    public Optional<AccountDeletionCode> findByEmail(EmailAddress email) {
        return codes.findById(email.value()).map(entity -> new AccountDeletionCode(
                new EmailAddress(entity.getEmail()),
                new UserIdentifier(entity.getUserId()),
                entity.getCodeHash(),
                entity.getAttempts(),
                entity.getExpiresAt(),
                entity.getCreatedAt(),
                entity.getConsumedAt()));
    }

    @Override
    public void deleteByEmail(EmailAddress email) {
        codes.deleteById(email.value());
    }
}
