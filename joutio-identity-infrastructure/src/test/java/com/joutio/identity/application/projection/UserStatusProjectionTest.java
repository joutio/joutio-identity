package com.joutio.identity.application.projection;

import com.joutio.axon.autoconfigure.erasure.AxonEventStoreErasureService;
import com.joutio.identity.domain.event.UserStatusEvent;
import com.joutio.identity.domain.model.UserStatus;
import com.joutio.identity.domain.port.out.UserStatusRepositoryPort;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class UserStatusProjectionTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:00:00Z");

    private final UserStatusRepositoryPort statuses = mock(UserStatusRepositoryPort.class);
    private final AxonEventStoreErasureService erasure = mock(AxonEventStoreErasureService.class);
    private final QueryUpdateEmitter emitter = mock(QueryUpdateEmitter.class);
    private final UserStatusProjection projection = new UserStatusProjection(statuses, erasure, emitter);

    @Test
    void savesTheCarriedStatusAndEmitsTheEvent() {
        UserStatus status = UserStatus.registered("u1").at(2);
        UserStatusEvent.UserStatusChangedEvent event = new UserStatusEvent.UserStatusChangedEvent("u1", status, 5, AT);

        projection.on(event, 2, AT);

        verify(statuses).save(status);
        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserStatusQuery.class), any(), update.capture());
        assertThat(((EventEnvelope) update.getValue()).sequenceNumber()).isEqualTo(2);
        assertThat(((EventEnvelope) update.getValue()).payload()).isEqualTo(event);
    }

    @Test
    void deletion_removesTheRowAndErasesTheAggregate() {
        projection.on(new UserStatusEvent.UserStatusDeletedEvent("u1", AT), 3, AT);

        verify(statuses).delete("u1");
        verify(erasure).eraseAggregates(List.of("status:u1"));
        verify(emitter).emit(eq(UserQuery.GetUserStatusQuery.class), any(), any(EventEnvelope.class));
    }
}
