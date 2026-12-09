package com.joutio.identity.application.projection;

import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.application.service.AccountDeletionCleanupService;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserAccountEvent;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserStatusEvent;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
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
    void registration_savesTheNewAccountAndEmitsTheEvent() {
        UserEvent.UserRegisteredEvent event = new UserEvent.UserRegisteredEvent(USER, EMAIL, null, AT);

        projection.on(event, 0, AT);

        verify(users).save(User.registered(event, 0));
        assertThat(emitted().payload()).isEqualTo(UserAccountEvent.of(event));
    }

    @Test
    void anEvent_isAppliedToTheAccountAndEmittedAtItsSequence() {
        when(users.findById(USER)).thenReturn(Optional.of(activeUser()));
        UserEvent.UserSuspendedEvent event = new UserEvent.UserSuspendedEvent(USER, EMAIL,
                new UserSuspensionIdentifier("s1"), UserSuspensionReason.HARASSMENT, new ModerationNote("internal"),
                new UserIdentifier("admin-1"), AT, null);

        projection.on(event, 12, AT);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(AccountStatus.SUSPENDED);
        assertThat(saved.getValue().version()).isEqualTo(12);
        EventEnvelope envelope = emitted();
        assertThat(envelope.aggregateId()).isEqualTo("user-1");
        assertThat(envelope.sequenceNumber()).isEqualTo(12);
        assertThat(envelope.payload()).isEqualTo(UserAccountEvent.of(event));
    }

    @Test
    void accountDeletion_cleansUpThenKeepsTheAnonymizedAccount() {
        User user = activeUser();
        when(users.findById(USER)).thenReturn(Optional.of(user));
        UserEvent.UserAccountDeletedEvent event = new UserEvent.UserAccountDeletedEvent(USER,
                new AccountDeletionIdentifier("deletion-1"), AT);

        projection.on(event, 9, AT);

        verify(deletionCleanup).cleanup(user, event);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(AccountStatus.DELETED);
        assertThat(saved.getValue().email()).isEqualTo(new EmailAddress("deleted-user-1@invalid.local"));
        assertThat(emitted().payload()).isEqualTo(new UserAccountEvent.UserAccountDeletedEvent(USER));
    }

    @Test
    void aPublicFact_isAlsoEmittedToTheStatusSubscribers() {
        when(users.findById(USER)).thenReturn(Optional.of(activeUser()));

        projection.on(new UserEvent.UserPremiumRevokedEvent(USER, new UserPremiumIdentifier("premium-1"), null,
                new UserIdentifier("admin-1"), AT), 4, AT);

        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserStatusQuery.class), any(), update.capture());
        EventEnvelope envelope = (EventEnvelope) update.getValue();
        assertThat(envelope.sequenceNumber()).isEqualTo(4);
        assertThat(envelope.payload()).isEqualTo(new UserStatusEvent.UserStatusPremiumRevokedEvent(USER));
    }

    private EventEnvelope emitted() {
        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserQuery.class), any(), update.capture());
        return (EventEnvelope) update.getValue();
    }

    private static User activeUser() {
        return User.registered(new UserEvent.UserRegisteredEvent(USER, EMAIL, null, AT), 0);
    }
}
