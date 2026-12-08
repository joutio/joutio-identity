package com.joutio.identity.application.projection;

import com.joutio.axon.autoconfigure.erasure.AxonEventStoreErasureService;
import com.joutio.identity.application.service.AccountDeletionCleanupService;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.eventhandling.Timestamp;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Read model du compte ({@code user_entry}) : chaque événement porte le compte entier, à sa version, écrit tel quel
 * puis émis à {@link UserQuery.GetUserQuery} en {@link EventEnvelope} au commit (ressource {@code account} et filtre
 * d'accès du BFF). La suppression nettoie d'abord les données locales du compte, puis efface ses agrégats de l'event
 * store ; le compte anonymisé reste stocké au statut {@code DELETED}.
 */
@Component
@ProcessingGroup("user-projection")
public class UserProjection {

    private static final Logger logger = LoggerFactory.getLogger(UserProjection.class);

    private final UserRepositoryPort users;
    private final AccountDeletionCleanupService deletionCleanupService;
    private final AxonEventStoreErasureService eventStoreErasureService;
    private final QueryUpdateEmitter emitter;

    public UserProjection(UserRepositoryPort users,
                          AccountDeletionCleanupService deletionCleanupService,
                          AxonEventStoreErasureService eventStoreErasureService,
                          QueryUpdateEmitter emitter) {
        this.users = users;
        this.deletionCleanupService = deletionCleanupService;
        this.eventStoreErasureService = eventStoreErasureService;
        this.emitter = emitter;
    }

    @EventHandler
    @Transactional
    public void on(UserEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        if (event instanceof UserEvent.UserAccountDeletedEvent deleted) {
            delete(deleted);
        } else if (users.findById(event.userId()).filter(user -> user.status() == AccountStatus.DELETED).isPresent()) {
            logger.warn("Événement d'un compte supprimé ignoré : userId={}, seq={}", event.userId(), sequence);
            return;
        }
        users.save(event.user());
        emitter.emit(UserQuery.GetUserQuery.class, query -> query.userId().equals(event.userId()),
                EventEnvelope.of(event.userId(), sequence, at, event));
    }

    /** Nettoyage local (e-mail, codes, sessions, signalements), puis effacement du compte et de ses fils. */
    private void delete(UserEvent.UserAccountDeletedEvent event) {
        String email = users.findById(event.userId()).map(User::email).orElse(null);
        List<String> erased = new ArrayList<>();
        erased.add(event.userId());
        erased.addAll(deletionCleanupService.reportThreadIds(event.userId()));
        deletionCleanupService.cleanup(event.userId(), email, event.deletionId(), event.deletedAt());
        eventStoreErasureService.eraseAggregates(erased);
        deletionCleanupService.markCompleted(event.deletionId());
        logger.info("User deleted and anonymized: userId={}, deletionId={}", event.userId(), event.deletionId());
    }
}
