package com.joutio.identity.application.projection;

import com.joutio.axon.autoconfigure.erasure.AxonEventStoreErasureService;
import com.joutio.identity.domain.command.UserStatusCommand;
import com.joutio.identity.domain.event.UserStatusEvent;
import com.joutio.identity.domain.port.out.UserStatusRepositoryPort;
import com.joutio.identity.domain.query.UserQuery.GetUserStatusQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.eventhandling.Timestamp;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Read model du statut public ({@code user_status}) : le record porté par l'événement, écrit tel quel puis émis à
 * {@link GetUserStatusQuery} en {@link EventEnvelope}. À la suppression, la ligne et l'agrégat {@code status:<userId>}
 * sont effacés ; l'événement de suppression est émis pour que le client oublie le statut.
 */
@Component
@ProcessingGroup("user-status-projection")
public class UserStatusProjection {

    private final UserStatusRepositoryPort statuses;
    private final AxonEventStoreErasureService eventStoreErasureService;
    private final QueryUpdateEmitter emitter;

    public UserStatusProjection(UserStatusRepositoryPort statuses,
                                AxonEventStoreErasureService eventStoreErasureService,
                                QueryUpdateEmitter emitter) {
        this.statuses = statuses;
        this.eventStoreErasureService = eventStoreErasureService;
        this.emitter = emitter;
    }

    @EventHandler
    @Transactional
    public void on(UserStatusEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        switch (event) {
            case UserStatusEvent.UserStatusChangedEvent changed -> statuses.save(changed.userStatus());
            case UserStatusEvent.UserStatusDeletedEvent deleted -> {
                statuses.delete(deleted.userId());
                eventStoreErasureService.eraseAggregates(List.of(UserStatusCommand.statusId(deleted.userId())));
            }
        }
        emitter.emit(GetUserStatusQuery.class, query -> query.userId().equals(event.userId()),
                EventEnvelope.of(event.userId(), sequence, at, event));
    }
}
