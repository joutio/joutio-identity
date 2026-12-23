package com.joutio.identity.application.service;

import com.joutio.axon.autoconfigure.erasure.AxonEventStoreErasureService;
import com.joutio.identity.application.port.out.AccessRevocationPort;
import com.joutio.identity.application.port.out.AccountDeletionAuditPort;
import com.joutio.identity.application.port.out.AccountDeletionCodeRepositoryPort;
import com.joutio.identity.application.port.out.EmailClaimPort;
import com.joutio.identity.application.port.out.LoginCodeRepositoryPort;
import com.joutio.identity.application.port.out.SignInRepositoryPort;
import com.joutio.identity.application.port.out.UserReportRepositoryPort;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.query.User;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Nettoyage local d'un compte supprimé : email, codes, connexions en cours, accès, signalements, puis effacement du compte et de ses fils
 * de signalements dans l'event store. Les autres services nettoient leurs données sur le même événement.
 */
@Service
@Component
public class AccountDeletionCleanupService {

    private final EmailClaimPort emailClaims;
    private final LoginCodeRepositoryPort loginCodes;
    private final SignInRepositoryPort signIns;
    private final AccountDeletionCodeRepositoryPort deletionCodes;
    private final UserReportRepositoryPort reports;
    private final AccessRevocationPort accesses;
    private final AccountDeletionAuditPort audit;
    private final AxonEventStoreErasureService eventStore;

    public AccountDeletionCleanupService(EmailClaimPort emailClaims,
                                         LoginCodeRepositoryPort loginCodes,
                                         SignInRepositoryPort signIns,
                                         AccountDeletionCodeRepositoryPort deletionCodes,
                                         UserReportRepositoryPort reports,
                                         AccessRevocationPort accesses,
                                         AccountDeletionAuditPort audit,
                                         AxonEventStoreErasureService eventStore) {
        this.emailClaims = emailClaims;
        this.loginCodes = loginCodes;
        this.signIns = signIns;
        this.deletionCodes = deletionCodes;
        this.reports = reports;
        this.accesses = accesses;
        this.audit = audit;
        this.eventStore = eventStore;
    }

    /** {@code user} : le compte avant sa suppression, qui porte encore son email. */
    public void cleanup(User user, UserEvent.UserAccountDeletedEvent event) {
        UserIdentifier userId = user.userId();
        audit.requested(event.deletionId(), userId, event.deletedAt());

        emailClaims.release(user.email(), userId);
        loginCodes.deleteByEmailCreatedBefore(user.email(), event.deletedAt());
        deletionCodes.deleteByEmail(user.email());
        signIns.deleteByUserId(user.userId());
        accesses.revokeAll(userId);

        List<String> erased = new ArrayList<>();
        erased.add(userId.value());
        for (UserReportThreadIdentifier threadId : reports.findThreadsInvolving(userId)) {
            erased.add(threadId.value());
        }
        reports.deleteInvolving(userId);
        eventStore.eraseAggregates(erased);

        audit.completed(event.deletionId(), event.deletedAt());
    }
}
