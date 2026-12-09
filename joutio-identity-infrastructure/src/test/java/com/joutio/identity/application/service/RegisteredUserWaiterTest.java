package com.joutio.identity.application.service;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RegisteredUserWaiterTest {

    private static final UserIdentifier USER = new UserIdentifier("u-1");

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final RegisteredUserWaiter waiter = new RegisteredUserWaiter(users);

    @Test
    void returnsAtOnceWhenTheAccountIsAlreadyProjected() {
        when(users.existsById(USER)).thenReturn(true);

        waiter.awaitReadable(USER);

        verify(users, times(1)).existsById(USER);
    }

    @Test
    void waitsUntilTheProjectionWritesTheAccount() {
        when(users.existsById(USER)).thenReturn(false, false, true);

        waiter.awaitReadable(USER);

        verify(users, times(3)).existsById(USER);
    }
}
