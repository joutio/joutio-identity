package com.joutio.identity.application.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.query.UserReport;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.Optional;

/** Les signalements servis, tels que {@code UserReportProjection} les tient. */
@SecondaryPort
public interface UserReportRepositoryPort {

    void save(UserReport report);

    Optional<UserReport> findById(UserReportIdentifier reportId);

    /** Les signalements reçus par le compte, du plus récent au plus ancien. */
    List<UserReport> findByTargetUserId(UserIdentifier targetUserId);

    /** Les fils où le compte est signalé ou signalant. */
    List<UserReportThreadIdentifier> findThreadsInvolving(UserIdentifier userId);

    /** Efface les signalements où le compte est signalé ou signalant. */
    void deleteInvolving(UserIdentifier userId);

    long countOpen();
}
