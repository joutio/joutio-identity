package com.joutio.identity.infrastructure.out.persistence.adapter;

import com.joutio.identity.application.port.out.AccountDeletionAuditPort;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.infrastructure.out.persistence.entity.AccountDeletionAuditJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.repository.AccountDeletionAuditJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@SecondaryAdapter
public class AccountDeletionAuditAdapter implements AccountDeletionAuditPort {

    private static final String REQUESTED = "REQUESTED";
    private static final String COMPLETED = "COMPLETED";

    private final AccountDeletionAuditJpaRepository audits;

    public AccountDeletionAuditAdapter(AccountDeletionAuditJpaRepository audits) {
        this.audits = audits;
    }

    @Override
    public void requested(AccountDeletionIdentifier deletionId, UserIdentifier userId, Instant at) {
        if (audits.existsById(deletionId.value())) {
            return;
        }
        AccountDeletionAuditJpaEntity audit = new AccountDeletionAuditJpaEntity();
        audit.setDeletionId(deletionId.value());
        audit.setUserId(userId.value());
        audit.setRequestedAt(at);
        audit.setStatus(REQUESTED);
        audits.save(audit);
    }

    @Override
    public void completed(AccountDeletionIdentifier deletionId, Instant at) {
        audits.findById(deletionId.value()).ifPresent(audit -> {
            audit.setStatus(COMPLETED);
            audit.setCompletedAt(at);
        });
    }
}
