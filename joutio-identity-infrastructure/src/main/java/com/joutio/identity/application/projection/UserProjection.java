package com.joutio.identity.application.projection;

import com.joutio.identity.application.service.AccountDeletionCleanupService;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserAccountEvent;
import com.joutio.identity.domain.query.UserQuery.GetUserQuery;
import com.joutio.identity.domain.query.UserQuery.GetUserStatusQuery;
import com.joutio.identity.domain.query.UserStatusEvent;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.eventhandling.Timestamp;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Les comptes servis ({@code user_entry}) : chaque {@link UserEvent} s'applique au compte ({@link User#apply}), qui est
 * enregistré, puis sa part du joueur ({@link UserAccountEvent}) est poussée aux abonnés de {@link GetUserQuery} et sa
 * part publique ({@link UserStatusEvent}) à ceux de {@link GetUserStatusQuery}, au commit. La suppression nettoie
 * d'abord les données locales du compte, qui porte encore son email.
 */
@Component
@ProcessingGroup("user-projection")
public class UserProjection {

    private final UserRepositoryPort users;
    private final AccountDeletionCleanupService deletionCleanup;
    private final QueryUpdateEmitter emitter;

    public UserProjection(UserRepositoryPort users,
                          AccountDeletionCleanupService deletionCleanup,
                          QueryUpdateEmitter emitter) {
        this.users = users;
        this.deletionCleanup = deletionCleanup;
        this.emitter = emitter;
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserRegisteredEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        users.save(User.registered(event, sequence));
        emit(event, sequence, at);
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserAccountDeletedEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        User user = find(event);
        deletionCleanup.cleanup(user, event);
        users.save(user.apply(event, sequence));
        emit(event, sequence, at);
    }

    @EventHandler
    @Transactional
    public void on(UserEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        User user = find(event);
        users.save(user.apply(event, sequence));
        emit(event, sequence, at);
    }

    private User find(UserEvent event) {
        return users.findById(event.userId())
                .orElseThrow(() -> new UserProblems.UserNotFoundProblem(event.userId()));
    }

    /** La part du joueur aux abonnés du compte, la part publique aux abonnés du statut, à la séquence du fait. */
    private void emit(UserEvent event, long sequence, Instant at) {
        String userId = event.userId().value();
        EventEnvelope accountEnvelope = EventEnvelope.of(userId, sequence, at, UserAccountEvent.of(event));
        emitter.emit(GetUserQuery.class, query -> query.userId().equals(event.userId()), accountEnvelope);
        UserStatusEvent.of(event).ifPresent(publicEvent -> {
            EventEnvelope publicEnvelope = EventEnvelope.of(userId, sequence, at, publicEvent);
            emitter.emit(GetUserStatusQuery.class, query -> query.userId().equals(event.userId()), publicEnvelope);
        });
    }
}
