package com.joutio.identity.application.projection;

import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.identity.application.service.AccountDeletionCleanupService;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserQuery.GetUserQuery;
import com.joutio.identity.domain.query.UserQuery.GetUserStatusQuery;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


/**
 * Les comptes servis ({@code user_entry}) : chaque {@link UserEvent} s'applique au compte ({@link User#apply}), qui est
 * enregistré, puis sa part du joueur ({@link UserAccount}) est poussée aux abonnés de {@link GetUserQuery} et sa
 * part publique ({@link UserStatus}) à ceux de {@link GetUserStatusQuery}, au commit. La suppression nettoie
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
    public void on(UserEvent.UserRegisteredEvent event, @SequenceNumber long sequence) {
        User user = User.registered(event, sequence);
        users.save(user);
        pushAccount(user);
        pushStatus(user);
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserAccountDeletedEvent event, @SequenceNumber long sequence) {
        User user = find(event);
        deletionCleanup.cleanup(user, event);
        User deleted = user.apply(event, sequence);
        users.save(deleted);
        pushAccount(deleted);
        emitter.complete(GetUserStatusQuery.class, query -> query.userId().equals(deleted.userId()));
    }

    @EventHandler
    @Transactional
    public void on(UserEvent event, @SequenceNumber long sequence) {
        User user = find(event);
        User next = user.apply(event, sequence);
        users.save(next);
        pushAccount(next);
        if (!UserStatus.of(next).sameForOthers(UserStatus.of(user))) {
            pushStatus(next);
        }
    }

    private User find(UserEvent event) {
        return users.findById(event.userId())
                .orElseThrow(() -> new UserProblems.UserNotFoundProblem(event.userId()));
    }

    /** La part du joueur aux abonnés du compte. */
    private void pushAccount(User user) {
        emitter.emit(GetUserQuery.class, query -> query.userId().equals(user.userId()), UserAccount.of(user));
    }

    /** La part publique aux abonnés du statut, seulement quand elle change. */
    private void pushStatus(User user) {
        emitter.emit(GetUserStatusQuery.class, query -> query.userId().equals(user.userId()), UserStatus.of(user));
    }
}
