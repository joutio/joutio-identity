package com.joutio.identity.infrastructure.out.persistence.adapter;

import com.joutio.identity.application.port.out.UserReportRepositoryPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportStatus;
import com.joutio.identity.domain.query.UserReport;
import com.joutio.identity.infrastructure.out.persistence.entity.UserReportJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.mapper.UserReportJpaEntityMapper;
import com.joutio.identity.infrastructure.out.persistence.repository.UserReportJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
@SecondaryAdapter
public class UserReportRepositoryAdapter implements UserReportRepositoryPort {

    private final UserReportJpaRepository reports;

    public UserReportRepositoryAdapter(UserReportJpaRepository reports) {
        this.reports = reports;
    }

    @Override
    @Transactional
    public void save(UserReport report) {
        reports.save(UserReportJpaEntityMapper.toEntity(report));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserReport> findById(UserReportIdentifier reportId) {
        return reports.findById(reportId.value()).map(UserReportJpaEntityMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserReport> findByTargetUserId(UserIdentifier targetUserId) {
        return reports.findByTargetUserIdOrderByCreatedAtDesc(targetUserId.value()).stream()
                .map(UserReportJpaEntityMapper::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserReportThreadIdentifier> findThreadsInvolving(UserIdentifier userId) {
        return involving(userId).stream()
                .map(UserReportJpaEntity::getThreadId)
                .distinct()
                .map(UserReportThreadIdentifier::new)
                .toList();
    }

    @Override
    @Transactional
    public void deleteInvolving(UserIdentifier userId) {
        reports.deleteAll(involving(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public long countOpen() {
        return reports.countByStatus(UserReportStatus.OPEN);
    }

    private List<UserReportJpaEntity> involving(UserIdentifier userId) {
        return reports.findByTargetUserIdOrReporterId(userId.value(), userId.value());
    }
}
