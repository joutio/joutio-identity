package com.joutio.identity.application.projection;

import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserStatus;
import java.time.LocalDate;
import static org.mockito.Mockito.never;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.application.service.AccountDeletionCleanupService;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserQuery;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserProjectionTest {

    private static final Instant AT = Instant.parse("2026-10-03T18:02:00Z");
    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final EmailAddress EMAIL = new EmailAddress("user@joutio.dev");

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final AccountDeletionCleanupService deletionCleanup = mock(AccountDeletionCleanupService.class);
    private final QueryUpdateEmitter emitter = mock(QueryUpdateEmitter.class);
    private final UserProjection projection = new UserProjection(users, deletionCleanup, emitter);

    @Test
    void registration_savesTheNewAccountAndPushesIt() {
        UserEvent.UserRegisteredEvent event = new UserEvent.UserRegisteredEvent(USER, EMAIL, null, AT);

        projection.on(event, 0);

        verify(users).save(User.registered(event, 0));
        assertThat(emitted()).isEqualTo(UserAccount.of(User.registered(event, 0)));
    }

    @Test
    void anEvent_isAppliedToTheAccountAndPushedAtItsSequence() {
        when(users.findById(USER)).thenReturn(Optional.of(activeUser()));
        UserEvent.UserSuspendedEvent event = new UserEvent.UserSuspendedEvent(USER, EMAIL,
                new UserSuspensionIdentifier("s1"), UserSuspensionReason.HARASSMENT, new ModerationNote("internal"),
                new UserIdentifier("admin-1"), AT, null);

        projection.on(event, 12);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(AccountStatus.SUSPENDED);
        assertThat(saved.getValue().version()).isEqualTo(12);
        assertThat(emitted()).isEqualTo(UserAccount.of(saved.getValue()));
    }

    @Test
    void accountDeletion_cleansUpThenKeepsTheAnonymizedAccount() {
        User user = activeUser();
        when(users.findById(USER)).thenReturn(Optional.of(user));
        UserEvent.UserAccountDeletedEvent event = new UserEvent.UserAccountDeletedEvent(USER,
                new AccountDeletionIdentifier("deletion-1"), AT);

        projection.on(event, 9);

        verify(deletionCleanup).cleanup(user, event);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(AccountStatus.DELETED);
        assertThat(saved.getValue().email()).isEqualTo(new EmailAddress("deleted-user-1@invalid.local"));
        assertThat(emitted()).isEqualTo(UserAccount.of(saved.getValue()));
        verify(emitter).complete(eq(UserQuery.GetUserStatusQuery.class), any());
    }

    @Test
    void aPublicChange_isAlsoPushedToTheStatusSubscribers() {
        when(users.findById(USER)).thenReturn(Optional.of(activeUser()));

        projection.on(new UserEvent.UserSuspendedEvent(USER, EMAIL, new UserSuspensionIdentifier("s1"),
                UserSuspensionReason.SPAM, new ModerationNote("internal"), new UserIdentifier("admin-1"), AT, null), 4);

        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserStatusQuery.class), any(), update.capture());
        UserStatus status = (UserStatus) update.getValue();
        assertThat(status.status()).isEqualTo(AccountStatus.SUSPENDED);
        assertThat(status.version()).isEqualTo(4);
    }

    @Test
    void aPrivateChange_isNotPushedToTheStatusSubscribers() {
        when(users.findById(USER)).thenReturn(Optional.of(activeUser()));

        projection.on(new UserEvent.UserBirthDateUpdatedEvent(USER, LocalDate.of(2000, 1, 1), USER, AT), 1);

        verify(emitter, never()).emit(eq(UserQuery.GetUserStatusQuery.class), any(), any(Object.class));
    }

    private UserAccount emitted() {
        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserQuery.class), any(), update.capture());
        return (UserAccount) update.getValue();
    }

    private static User activeUser() {
        return User.registered(new UserEvent.UserRegisteredEvent(USER, EMAIL, null, AT), 0);
    }
}
