package com.joutio.identity.infrastructure.out.persistence.adapter;

import com.joutio.identity.domain.model.UserStatus;
import com.joutio.identity.domain.port.out.UserStatusRepositoryPort;
import com.joutio.identity.infrastructure.out.persistence.entity.UserStatusEntity;
import com.joutio.identity.infrastructure.out.persistence.repository.UserStatusJpaRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class UserStatusRepositoryAdapter implements UserStatusRepositoryPort {

    private final UserStatusJpaRepository statuses;

    public UserStatusRepositoryAdapter(UserStatusJpaRepository statuses) {
        this.statuses = statuses;
    }

    @Override
    public void save(UserStatus status) {
        UserStatusEntity entity = new UserStatusEntity();
        entity.setUserId(status.userId());
        entity.setStatus(status.status());
        entity.setSuspendedUntil(status.suspendedUntil());
        entity.setPremium(status.premium());
        entity.setPremiumUntil(status.premiumUntil());
        entity.setVersion(status.version());
        statuses.save(entity);
    }

    @Override
    public Optional<UserStatus> find(String userId) {
        return statuses.findById(userId).map(entity -> new UserStatus(entity.getUserId(), entity.getStatus(),
                entity.getSuspendedUntil(), entity.isPremium(), entity.getPremiumUntil(), entity.getVersion()));
    }

    @Override
    public void delete(String userId) {
        statuses.deleteById(userId);
    }
}
