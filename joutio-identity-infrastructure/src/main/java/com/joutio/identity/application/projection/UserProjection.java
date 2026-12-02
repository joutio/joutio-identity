package com.joutio.identity.application.projection;

import com.joutio.axon.autoconfigure.erasure.AxonEventStoreErasureService;
import com.joutio.identity.application.service.AccountDeletionCleanupService;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.model.AccountResponse;
import com.joutio.identity.domain.model.PlayerStatusResponse;
import com.joutio.identity.domain.model.UserResponse;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserPremium;
import com.joutio.identity.domain.model.UserSuspension;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.event.UserEvent.UserAccountDeletedEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * UserProjection - Event Handlers pour maintenir les projections read-only
 */
@Component
@ProcessingGroup("user-projection")
public class UserProjection {

    private static final Logger logger = LoggerFactory.getLogger(UserProjection.class);

    private final UserRepositoryPort userRepositoryPort;
    private final AccountDeletionCleanupService deletionCleanupService;
    private final AxonEventStoreErasureService eventStoreErasureService;
    private final QueryUpdateEmitter emitter;
    private final AccountPolicy accountPolicy;

    public UserProjection(UserRepositoryPort userRepositoryPort,
                          AccountDeletionCleanupService deletionCleanupService,
                          AxonEventStoreErasureService eventStoreErasureService,
                          QueryUpdateEmitter emitter,
                          AccountPolicy accountPolicy) {
        this.accountPolicy = accountPolicy;
        this.userRepositoryPort = userRepositoryPort;
        this.deletionCleanupService = deletionCleanupService;
        this.eventStoreErasureService = eventStoreErasureService;
        this.emitter = emitter;
    }

    /**
     * Écoute UserRegisteredEvent et crée le profil utilisateur
     */
    @EventHandler
    @Transactional
    public void on(UserEvent.UserRegisteredEvent event, @SequenceNumber long sequence) {
        if (userRepositoryPort.findById(event.userId())
                .filter(user -> user.status() == AccountStatus.DELETED)
                .isPresent()) {
            logger.warn("Ignoring registration replay for deleted user {}", event.userId());
            return;
        }

        Set<SocialProvider> linkedAccounts = new HashSet<>();

        if (event.provider() != null) {
            linkedAccounts.add(event.provider());
        }

        User user = new User(
                event.userId(),
                event.email(),
                linkedAccounts,
                event.createdAt(),
                AccountStatus.ACTIVE,
                null
        );

        save(sequence, user);

        logger.info("User projected: userId={}", event.userId());
    }

    /**
     * Écoute SocialProviderLinkedEvent et met à jour les providers liés.
     */
    @EventHandler
    @Transactional
    public void on(UserEvent.SocialProviderLinkedEvent event, @SequenceNumber long sequence) {
        userRepositoryPort.findById(event.userId()).ifPresentOrElse(user -> {
            if (user.status() == AccountStatus.DELETED) {
                return;
            }
            Set<SocialProvider> linkedAccounts = new HashSet<>(user.linkedSocialAccounts());
            linkedAccounts.add(event.provider());

            save(sequence, user.withLinkedSocialAccounts(linkedAccounts));

            logger.info("Social provider linked: userId={}, provider={}", event.userId(), event.provider());
        }, () -> logger.warn("Cannot link social provider: user not projected yet, userId={}", event.userId()));
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserSuspendedEvent event, @SequenceNumber long sequence) {
        userRepositoryPort.findById(event.userId()).ifPresentOrElse(user -> {
            if (user.status() == AccountStatus.DELETED) {
                return;
            }
            UserSuspension suspension = new UserSuspension(
                    event.suspensionId(),
                    event.reason(),
                    event.note(),
                    event.suspendedBy(),
                    event.suspendedAt(),
                    event.suspendedUntil(),
                    null,
                    null,
                    null,
                    null);
            save(sequence, user.withStatus(AccountStatus.SUSPENDED, suspension));
            logger.info("User suspended: userId={}, until={}", event.userId(), event.suspendedUntil());
        }, () -> logger.warn("Cannot suspend: user not projected yet, userId={}", event.userId()));
    }

    @EventHandler
    @Transactional
    public void on(UserAccountDeletedEvent event, @SequenceNumber long sequence) {
        User existing = userRepositoryPort.findById(event.userId()).orElse(null);
        var reportThreads = deletionCleanupService.reportThreadIds(event.userId());
        deletionCleanupService.cleanup(
                event.userId(),
                existing == null ? null : existing.email(),
                event.deletionId(),
                event.deletedAt());
        save(sequence, new User(
                event.userId(),
                "deleted-" + event.userId() + "@invalid.local",
                new HashSet<>(),
                existing == null
                        ? (event.deletedAt() == null ? java.time.Instant.now() : event.deletedAt())
                        : existing.createdAt(),
                AccountStatus.DELETED,
                null));
        java.util.List<String> erasedAggregates = new java.util.ArrayList<>();
        erasedAggregates.add(event.userId());
        if (reportThreads != null) {
            erasedAggregates.addAll(reportThreads);
        }
        eventStoreErasureService.eraseAggregates(erasedAggregates);
        deletionCleanupService.markCompleted(event.deletionId());
        logger.info("User deleted and anonymized: userId={}, deletionId={}", event.userId(), event.deletionId());
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserReinstatedEvent event, @SequenceNumber long sequence) {
        userRepositoryPort.findById(event.userId()).ifPresentOrElse(user -> {
            if (user.status() == AccountStatus.DELETED) {
                return;
            }
            UserSuspension suspension = user.suspension();
            if (suspension != null) {
                suspension = suspension.reinstated(
                        event.reinstatedAt(),
                        event.reinstatedBy(),
                        event.reason(),
                        event.note());
            }
            save(sequence, user.withStatus(AccountStatus.ACTIVE, suspension));
            logger.info("User reinstated: userId={}, reason={}", event.userId(), event.reason());
        }, () -> logger.warn("Cannot reinstate: user not projected yet, userId={}", event.userId()));
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserPremiumGrantedEvent event, @SequenceNumber long sequence) {
        userRepositoryPort.findById(event.userId()).ifPresentOrElse(user -> {
            if (user.status() == AccountStatus.DELETED) {
                return;
            }
            save(sequence, user.withPremium(new UserPremium(
                    event.source(), event.premiumUntil(), event.grantedBy(), event.grantedAt())));
            logger.info("Premium granted: userId={}, source={}, until={}",
                    event.userId(), event.source(), event.premiumUntil());
        }, () -> logger.warn("Cannot grant premium: user not projected yet, userId={}", event.userId()));
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserPremiumRevokedEvent event, @SequenceNumber long sequence) {
        userRepositoryPort.findById(event.userId()).ifPresentOrElse(user -> {
            if (user.status() == AccountStatus.DELETED) {
                return;
            }
            save(sequence, user.withPremium(null));
            logger.info("Premium revoked: userId={}, source={}", event.userId(), event.source());
        }, () -> logger.warn("Cannot revoke premium: user not projected yet, userId={}", event.userId()));
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserBirthDateSetEvent event, @SequenceNumber long sequence) {
        userRepositoryPort.findById(event.userId()).ifPresentOrElse(user -> {
            if (user.status() == AccountStatus.DELETED) {
                return;
            }
            save(sequence, user.withBirthDate(event.birthDate()));
            // Donnée privée : jamais journalisée.
            logger.info("Birth date set: userId={}", event.userId());
        }, () -> logger.warn("Cannot set birth date: user not projected yet, userId={}", event.userId()));
    }

    /**
     * Acceptation des CGU : version et date conservées comme preuve du consentement.
     */
    @EventHandler
    @Transactional
    public void on(UserEvent.UserTermsAcceptedEvent event, @SequenceNumber long sequence) {
        userRepositoryPort.findById(event.userId()).ifPresentOrElse(user -> {
            if (user.status() == AccountStatus.DELETED) {
                return;
            }
            save(sequence, user.withTermsAccepted(event.version(), event.acceptedAt()));
            logger.info("Terms {} accepted: userId={}", event.version(), event.userId());
        }, () -> logger.warn("Cannot record terms acceptance: user not projected yet, userId={}", event.userId()));
    }

    /**
     * Écrit le compte à la version {@code sequence}, puis émet au commit sa valeur entière : au filtre d'accès du BFF
     * ({@link UserQuery.GetUserQuery}, statut supprimé compris), au statut public et au compte privé. Un compte supprimé n'émet plus de compte privé (avenant ADR 0002 du
     * 2026-12-01).
     */
    private void save(long sequence, User user) {
        User versioned = user.withVersion(sequence);
        userRepositoryPort.save(versioned);
        String userId = user.userId();
        emitter.emit(UserQuery.GetUserQuery.class, query -> query.userId().equals(userId), UserResponse.of(versioned));
        emitter.emit(UserQuery.GetPlayerStatusQuery.class, query -> query.userId().equals(userId),
                PlayerStatusResponse.of(versioned));
        if (versioned.status() != AccountStatus.DELETED) {
            emitter.emit(UserQuery.GetAccountQuery.class, query -> query.userId().equals(userId),
                    AccountResponse.of(versioned, accountPolicy));
        }
    }
}
