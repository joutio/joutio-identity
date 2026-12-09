package com.joutio.identity.infrastructure.out.persistence.adapter;

import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.port.out.EmailClaimPort;
import com.joutio.identity.infrastructure.out.persistence.entity.EmailClaimJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.repository.EmailClaimJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Insertion immédiate ({@code saveAndFlush}) : la contrainte unique tranche dans l'appel, pas au commit. */
@Component
@SecondaryAdapter
public class EmailClaimAdapter implements EmailClaimPort {

    private final EmailClaimJpaRepository claims;

    public EmailClaimAdapter(EmailClaimJpaRepository claims) {
        this.claims = claims;
    }

    @Override
    public boolean claim(EmailAddress email, UserIdentifier userId) {
        EmailClaimJpaEntity claim = new EmailClaimJpaEntity();
        claim.setEmail(email.value());
        claim.setUserId(userId.value());
        claim.setCreatedAt(Instant.now());
        try {
            claims.saveAndFlush(claim);
            return true;
        } catch (DataIntegrityViolationException alreadyClaimed) {
            return false;
        }
    }

    @Override
    public void release(EmailAddress email, UserIdentifier userId) {
        claims.findById(email.value())
                .filter(claim -> claim.getUserId().equals(userId.value()))
                .ifPresent(claims::delete);
    }
}
