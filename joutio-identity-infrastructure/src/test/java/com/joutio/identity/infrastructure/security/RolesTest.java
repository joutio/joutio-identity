package com.joutio.identity.infrastructure.security;

import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RolesTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final Roles roles = new Roles(users);

    @Test
    void aStaffAccountGetsUserAndAdminRoles() {
        when(users.findById(USER)).thenReturn(Optional.of(user(true)));

        assertEquals(List.of(Roles.ROLE_USER, Roles.ROLE_ADMIN), authoritiesOf(USER));
    }

    @Test
    void aRegularAccountGetsOnlyUserRole() {
        when(users.findById(USER)).thenReturn(Optional.of(user(false)));

        assertEquals(List.of(Roles.ROLE_USER), authoritiesOf(USER));
    }

    @Test
    void anAccountNotYetProjectedGetsOnlyUserRole() {
        when(users.findById(USER)).thenReturn(Optional.empty());

        assertEquals(List.of(Roles.ROLE_USER), authoritiesOf(USER));
    }

    private static User user(boolean staff) {
        User registered = User.registered(new UserEvent.UserRegisteredEvent(USER, new EmailAddress("player@example.com"),
                null, Instant.parse("2026-12-20T10:00:00Z")), 0);
        return registered.toBuilder().staff(staff).build();
    }

    private List<String> authoritiesOf(UserIdentifier userId) {
        return roles.forUser(userId).stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }
}
