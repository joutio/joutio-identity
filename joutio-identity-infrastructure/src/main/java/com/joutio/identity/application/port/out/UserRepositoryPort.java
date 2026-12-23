package com.joutio.identity.application.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.User;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Les comptes servis, tels que {@code UserProjection} les tient, et leurs compteurs de signalements. */
@SecondaryPort
public interface UserRepositoryPort {

    void save(User user);

    Optional<User> findById(UserIdentifier userId);

    /** Le compte non supprimé qui porte cet email. */
    Optional<User> findByEmail(EmailAddress email);

    boolean existsById(UserIdentifier userId);

    Optional<AdminUser> findAdminUser(UserIdentifier userId);

    /** Le catalogue de la console, filtré et trié par {@code request}. */
    SearchResponse<AdminUser> findAdminUsers(SearchRequest request);

    /** Comptes suspendus dont l'échéance est passée, les plus anciens d'abord (balayeur). */
    List<UserIdentifier> findExpiredSuspensions(Instant now);

    /** Un signalement reçu par le compte : un ouvert et un au total de plus. */
    void reportReceived(UserIdentifier userId, Instant reportedAt);

    /** Un signalement du compte tranché : un ouvert de moins. */
    void reportReviewed(UserIdentifier userId);

    long countSuspended();

    long countReported();
}
