package com.joutio.identity.application.service;

import com.joutio.identity.application.port.out.AccessRevocationPort;
import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserSuspension;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Révoque les accès persistés d'un compte suspendu. Au rejeu, une ancienne suspension ne déconnecte pas un compte
 * depuis réintégré ou re-suspendu : seule la suspension en cours compte.
 */
@Service
@Component
public class AccountAccessRevocationService {

    private final UserRepositoryPort users;
    private final AccessRevocationPort accesses;

    public AccountAccessRevocationService(UserRepositoryPort users, AccessRevocationPort accesses) {
        this.users = users;
        this.accesses = accesses;
    }

    public void revokeIfCurrent(UserIdentifier userId, UserSuspensionIdentifier suspensionId) {
        Optional<User> user = users.findById(userId);
        if (user.isEmpty() || !isCurrentSuspension(user.get(), suspensionId)) {
            return;
        }
        accesses.revokeAll(userId);
    }

    private static boolean isCurrentSuspension(User user, UserSuspensionIdentifier suspensionId) {
        UserSuspension current = user.currentSuspension();
        if (current == null) {
            return false;
        }
        return current.suspensionId().equals(suspensionId);
    }
}
