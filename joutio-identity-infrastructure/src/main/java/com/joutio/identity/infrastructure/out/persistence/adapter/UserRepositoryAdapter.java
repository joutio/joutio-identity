package com.joutio.identity.infrastructure.out.persistence.adapter;

import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.infrastructure.out.persistence.entity.UserJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.mapper.UserJpaEntityMapper;
import com.joutio.identity.infrastructure.out.persistence.repository.UserJpaRepository;
import com.joutio.microservice.core.domain.model.search.SortDirection;
import com.joutio.microservice.core.infrastructure.adapter.AnnotationSearchableEntity;
import com.joutio.microservice.core.infrastructure.adapter.JpaSearchAdapter;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
@SecondaryAdapter
public class UserRepositoryAdapter implements UserRepositoryPort {

    private static final SortRequest MOST_RECENT_FIRST = new SortRequest("createdAt", SortDirection.DESC);

    private final UserJpaRepository users;
    private final JpaSearchAdapter<UserJpaEntity> catalog;

    public UserRepositoryAdapter(UserJpaRepository users) {
        this.users = users;
        this.catalog = new JpaSearchAdapter<>(users, new AnnotationSearchableEntity(UserJpaEntity.class));
    }

    @Override
    @Transactional
    public void save(User user) {
        UserJpaEntity entity = users.findById(user.userId().value()).orElseGet(UserJpaEntity::new);
        UserJpaEntityMapper.write(user, entity);
        users.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findById(UserIdentifier userId) {
        return users.findById(userId.value()).map(UserJpaEntityMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByEmail(EmailAddress email) {
        return users.findFirstByEmailIgnoreCaseAndStatusNot(email.value(), AccountStatus.DELETED.name())
                .map(UserJpaEntityMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsById(UserIdentifier userId) {
        return users.existsById(userId.value());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AdminUser> findAdminUser(UserIdentifier userId) {
        return users.findById(userId.value()).map(UserJpaEntityMapper::toAdminUser);
    }

    /** La recherche de la console ; plus récents d'abord sans tri demandé. */
    @Override
    @Transactional(readOnly = true)
    public SearchResponse<AdminUser> findAdminUsers(SearchRequest request) {
        List<SortRequest> sorts = new ArrayList<>();
        if (request.sorts() != null) {
            sorts.addAll(request.sorts());
        }
        if (sorts.isEmpty()) {
            sorts.add(MOST_RECENT_FIRST);
        }
        SearchRequest sorted = new SearchRequest(request.query(), request.filters(), sorts, request.page());
        return catalog.findAll(sorted).map(UserJpaEntityMapper::toAdminUser);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserIdentifier> findExpiredSuspensions(Instant now) {
        return users.findTop100ByStatusAndSuspendedUntilLessThanEqualOrderBySuspendedUntilAsc(
                        AccountStatus.SUSPENDED.name(), now).stream()
                .map(entity -> new UserIdentifier(entity.getUserId()))
                .toList();
    }

    @Override
    @Transactional
    public void reportReceived(UserIdentifier userId, Instant reportedAt) {
        users.findById(userId.value()).ifPresent(entity -> {
            entity.setOpenReports(entity.getOpenReports() + 1);
            entity.setTotalReports(entity.getTotalReports() + 1);
            entity.setLastReportedAt(reportedAt);
        });
    }

    @Override
    @Transactional
    public void reportReviewed(UserIdentifier userId) {
        users.findById(userId.value()).ifPresent(entity -> entity.setOpenReports(entity.getOpenReports() - 1));
    }

    @Override
    @Transactional(readOnly = true)
    public long countSuspended() {
        return users.countByStatus(AccountStatus.SUSPENDED.name());
    }

    @Override
    @Transactional(readOnly = true)
    public long countReported() {
        return users.countByOpenReportsGreaterThan(0);
    }
}
