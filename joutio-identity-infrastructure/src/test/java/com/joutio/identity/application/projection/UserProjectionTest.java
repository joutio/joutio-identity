package com.joutio.identity.application.projection;

import com.joutio.axon.autoconfigure.erasure.AxonEventStoreErasureService;
import com.joutio.identity.application.service.AccountDeletionCleanupService;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.event.UserEvent.UserAccountDeletedEvent;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserSuspension;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserProjectionTest {

    private static final Instant AT = Instant.parse("2026-10-03T18:02:00Z");

    private final UserRepositoryPort repository = mock(UserRepositoryPort.class);
    private final AccountDeletionCleanupService deletionCleanupService = mock(AccountDeletionCleanupService.class);
    private final AxonEventStoreErasureService eventStoreErasureService = mock(AxonEventStoreErasureService.class);
    private final QueryUpdateEmitter emitter = mock(QueryUpdateEmitter.class);
    private final UserProjection projection = new UserProjection(
            repository, deletionCleanupService, eventStoreErasureService, emitter);

    @Test
    void savesTheCarriedAccountAndEmitsTheEventAtItsSequence() {
        User suspended = activeUser().withStatus(AccountStatus.SUSPENDED, new UserSuspension("s1",
                UserSuspensionReason.HARASSMENT, "internal", "admin-1", AT, null, null, null, null, null))
                .withVersion(12);
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));
        UserEvent.UserSuspendedEvent event = new UserEvent.UserSuspendedEvent("user-1", "user@joutio.dev", "s1",
                UserSuspensionReason.HARASSMENT, "internal", "admin-1", AT, null, suspended);

        projection.on(event, 12, AT);

        verify(repository).save(suspended);
        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserQuery.class), any(), update.capture());
        EventEnvelope envelope = (EventEnvelope) update.getValue();
        assertThat(envelope.aggregateId()).isEqualTo("user-1");
        assertThat(envelope.sequenceNumber()).isEqualTo(12);
        assertThat(envelope.payload()).isEqualTo(event);
    }

    @Test
    void anEventOfADeletedAccount_isIgnored() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser().deleted()));

        projection.on(new UserEvent.UserLoggedInEvent("user-1", AT, activeUser().withVersion(5)), 5, AT);

        verify(repository, never()).save(any());
        verifyNoInteractions(emitter);
    }

    @Test
    void accountDeletion_cleansUpErasesAndKeepsTheAnonymizedAccount() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));
        when(deletionCleanupService.reportThreadIds("user-1")).thenReturn(List.of("thread-1"));
        User deleted = activeUser().deleted().withVersion(9);

        projection.on(new UserAccountDeletedEvent("user-1", "deletion-1", AT, deleted), 9, AT);

        verify(deletionCleanupService).cleanup("user-1", "user@joutio.dev", "deletion-1", AT);
        verify(eventStoreErasureService).eraseAggregates(List.of("user-1", "thread-1"));
        verify(deletionCleanupService).markCompleted("deletion-1");
        verify(repository).save(deleted);
        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserQuery.class), any(), update.capture());
        User emitted = ((UserEvent) ((EventEnvelope) update.getValue()).payload()).user();
        assertThat(emitted.status()).isEqualTo(AccountStatus.DELETED);
        assertThat(emitted.email()).isEqualTo("deleted-user-1@invalid.local");
        assertThat(emitted.birthDate()).isNull();
    }

    private static User activeUser() {
        return new User("user-1", "user@joutio.dev", Set.of(), AT);
    }
}
