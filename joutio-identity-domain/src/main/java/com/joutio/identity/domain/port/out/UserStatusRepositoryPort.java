package com.joutio.identity.domain.port.out;

import com.joutio.identity.domain.model.UserStatus;

import java.util.Optional;

/** Read model du statut public ({@code user_status}). */
public interface UserStatusRepositoryPort {

    void save(UserStatus status);

    Optional<UserStatus> find(String userId);

    void delete(String userId);
}
