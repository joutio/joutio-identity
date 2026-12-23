package com.joutio.identity.infrastructure.security;

import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Rôles applicatifs émis dans le claim JWT {@code roles}.
 * <p>
 * Un compte administrateur de Joutio (fait {@code UserStaffGrantedEvent}, le compte système dès son inscription)
 * reçoit {@link #ROLE_ADMIN} en plus de {@link #ROLE_USER}. Ce claim est consommé en aval (ex. Grafana via
 * {@code role_attribute_path}).
 */
@Component
public class Roles {

    static final String ROLE_USER = "ROLE_USER";
    static final String ROLE_ADMIN = "ROLE_ADMIN";

    private final UserRepositoryPort users;

    public Roles(UserRepositoryPort users) {
        this.users = users;
    }

    /** Un compte pas encore projeté n'a que {@code ROLE_USER}. */
    public List<GrantedAuthority> forUser(UserIdentifier userId) {
        boolean staff = users.findById(userId).map(User::staff).orElse(false);
        if (staff) {
            return List.of(new SimpleGrantedAuthority(ROLE_USER), new SimpleGrantedAuthority(ROLE_ADMIN));
        }
        return List.of(new SimpleGrantedAuthority(ROLE_USER));
    }
}
