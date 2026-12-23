package com.joutio.identity.application.service;

import com.joutio.identity.application.port.out.AccessRevocationPort;
import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserSuspension;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AccountAccessRevocationServiceTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final AccessRevocationPort accesses = mock(AccessRevocationPort.class);
    private final AccountAccessRevocationService service = new AccountAccessRevocationService(users, accesses);

    @Test
    void activeAccount_isNotRevoked() {
        when(users.findById(USER)).thenReturn(Optional.of(active()));

        service.revokeIfCurrent(USER, new UserSuspensionIdentifier("s1"));

        verifyNoInteractions(accesses);
    }

    @Test
    void staleSuspension_isNotRevoked() {
        when(users.findById(USER)).thenReturn(Optional.of(suspended("s2")));

        service.revokeIfCurrent(USER, new UserSuspensionIdentifier("s1"));

        verifyNoInteractions(accesses);
    }

    @Test
    void currentSuspension_revokesAllAccesses() {
        when(users.findById(USER)).thenReturn(Optional.of(suspended("s1")));

        service.revokeIfCurrent(USER, new UserSuspensionIdentifier("s1"));

        verify(accesses).revokeAll(USER);
    }

    private static User suspended(String suspensionId) {
        Instant now = Instant.now();
        UserSuspension suspension = new UserSuspension(new UserSuspensionIdentifier(suspensionId),
                UserSuspensionReason.SPAM, null, new UserIdentifier("admin-1"), now, now.plusSeconds(3600),
                null, null, null, null);
        return active().toBuilder().status(AccountStatus.SUSPENDED).suspensions(List.of(suspension)).build();
    }

    private static User active() {
        return User.registered(new UserEvent.UserRegisteredEvent(USER, new EmailAddress("user@joutio.dev"), null, Instant.now()), 0);
    }
}
