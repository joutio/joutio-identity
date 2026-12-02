package com.joutio.identity.application.handler.query;

import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.model.AccountResponse;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.PlayerStatusResponse;
import com.joutio.identity.domain.model.UserResponse;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.UserQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Handler Axon — Point d'entrée des queries sur le bus Axon.
 * Délègue aux ports sortants. Ne contient aucune logique propre.
 * UserQueryService fait la même chose pour les appels locaux (intra-service).
 */
@Component
public class UserQueryHandler {

    private final UserRepositoryPort userReadPort;

    private final AccountPolicy accountPolicy;

    public UserQueryHandler(UserRepositoryPort userReadPort, AccountPolicy accountPolicy) {
        this.userReadPort = userReadPort;
        this.accountPolicy = accountPolicy;
    }

    @QueryHandler
    public SearchResponse<User> handle(UserQuery.UserSearchQuery query) {
        return userReadPort.findAll(query.request());
    }

    @QueryHandler
    public boolean handle(UserQuery.UserExistsByEmailQuery query) {
        return userReadPort.existsByEmail(query.email());
    }

    @QueryHandler
    public boolean handle(UserQuery.UserExistsByIdQuery query) {
        return userReadPort.existsById(query.userId());
    }

    /** Le compte en ressource ; ses événements publics viennent de {@code UserProjection}. */
    @QueryHandler
    public UserResponse handle(UserQuery.GetUserQuery query) {
        return userReadPort.findById(query.userId())
                .map(UserResponse::of)
                .orElseThrow(() -> new UserProblems.UserNotFoundProblem(query.userId()));
    }

    /** Le compte privé en ressource, {@code null} s'il n'existe pas ou est supprimé ; ses écritures viennent de {@code UserProjection}. */
    @QueryHandler
    public AccountResponse handle(UserQuery.GetAccountQuery query) {
        return userReadPort.findById(query.userId())
                .filter(user -> user.status() != AccountStatus.DELETED)
                .map(user -> AccountResponse.of(user, accountPolicy))
                .orElse(null);
    }

    /** Le statut public en ressource, {@code null} sans compte ; ses écritures viennent de {@code UserProjection}. */
    @QueryHandler
    public PlayerStatusResponse handle(UserQuery.GetPlayerStatusQuery query) {
        return userReadPort.findById(query.userId()).map(PlayerStatusResponse::of).orElse(null);
    }

    @QueryHandler
    public Optional<User> handle(UserQuery.FindUserQuery query) {
        return userReadPort.findById(query.userId());
    }

    @QueryHandler
    public Optional<User> handle(UserQuery.FindUserByEmailQuery query) {
        return userReadPort.findByEmail(query.email());
    }

    @QueryHandler
    public List<User> handle(UserQuery.GetUsersByIdsQuery query) {
        return userReadPort.findAllByIds(query.userIds());
    }
}
