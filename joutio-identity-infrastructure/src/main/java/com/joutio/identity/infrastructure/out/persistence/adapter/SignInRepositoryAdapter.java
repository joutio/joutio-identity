package com.joutio.identity.infrastructure.out.persistence.adapter;

import com.joutio.identity.application.port.out.SignInRepositoryPort;
import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.RequiredAction;
import com.joutio.identity.domain.model.SignIn;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.identity.infrastructure.out.persistence.entity.SignInJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.repository.SignInJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@SecondaryAdapter
public class SignInRepositoryAdapter implements SignInRepositoryPort {

    private static final String SEPARATOR = ",";

    private final SignInJpaRepository signIns;

    public SignInRepositoryAdapter(SignInJpaRepository signIns) {
        this.signIns = signIns;
    }

    @Override
    public void save(SignIn signIn) {
        SignInJpaEntity entity = new SignInJpaEntity();
        entity.setSignInId(signIn.signInId().value());
        entity.setUserId(signIn.userId().value());
        entity.setChannel(signIn.channel().name());
        entity.setPendingActions(signIn.pendingActions().stream()
                .map(RequiredAction::name)
                .collect(Collectors.joining(SEPARATOR)));
        entity.setExpiresAt(signIn.expiresAt());
        signIns.save(entity);
    }

    @Override
    public Optional<SignIn> findById(SignInIdentifier signInId) {
        return signIns.findById(signInId.value()).map(SignInRepositoryAdapter::toSignIn);
    }

    @Override
    public void deleteById(SignInIdentifier signInId) {
        signIns.deleteById(signInId.value());
    }

    @Override
    @Transactional
    public void deleteByUserId(UserIdentifier userId) {
        signIns.deleteByUserId(userId.value());
    }

    @Override
    @Transactional
    public void deleteExpiredBefore(Instant now) {
        signIns.deleteByExpiresAtBefore(now);
    }

    private static SignIn toSignIn(SignInJpaEntity entity) {
        List<RequiredAction> actions = entity.getPendingActions().isEmpty()
                ? List.of()
                : Arrays.stream(entity.getPendingActions().split(SEPARATOR)).map(RequiredAction::valueOf).toList();
        return new SignIn(
                new SignInIdentifier(entity.getSignInId()),
                new UserIdentifier(entity.getUserId()),
                SignInChannel.valueOf(entity.getChannel()),
                actions,
                entity.getExpiresAt());
    }
}
