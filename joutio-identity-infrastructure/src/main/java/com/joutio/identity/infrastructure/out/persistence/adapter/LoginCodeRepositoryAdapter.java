package com.joutio.identity.infrastructure.out.persistence.adapter;

import com.joutio.identity.application.port.out.LoginCodeRepositoryPort;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.LoginCode;
import com.joutio.identity.infrastructure.out.persistence.entity.LoginCodeJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.repository.LoginCodeJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Component
@SecondaryAdapter
public class LoginCodeRepositoryAdapter implements LoginCodeRepositoryPort {

    private final LoginCodeJpaRepository codes;

    public LoginCodeRepositoryAdapter(LoginCodeJpaRepository codes) {
        this.codes = codes;
    }

    @Override
    public void save(LoginCode code) {
        LoginCodeJpaEntity entity = new LoginCodeJpaEntity();
        entity.setEmail(code.email().value());
        entity.setCodeHash(code.codeHash());
        entity.setAttempts(code.attempts());
        entity.setExpiresAt(code.expiresAt());
        entity.setCreatedAt(code.createdAt());
        entity.setConsumedAt(code.consumedAt());
        codes.save(entity);
    }

    @Override
    public Optional<LoginCode> findByEmail(EmailAddress email) {
        return codes.findById(email.value()).map(entity -> new LoginCode(
                new EmailAddress(entity.getEmail()),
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

    @Override
    @Transactional
    public void deleteByEmailCreatedBefore(EmailAddress email, Instant cutoff) {
        codes.deleteByEmailAndCreatedAtBefore(email.value(), cutoff);
    }
}
