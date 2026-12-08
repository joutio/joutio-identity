package com.joutio.identity.application.handler.query;

import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserStatus;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.port.out.UserStatusRepositoryPort;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.identity.domain.query.UserQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Lectures du compte sur le bus : les records tels qu'ils sont stockés, leurs événements émis par les projections
 * ({@code UserProjection}, {@code UserStatusProjection}). Aucune logique propre.
 */
@Component
public class UserQueryHandler {

    private final UserRepositoryPort userReadPort;
    private final UserStatusRepositoryPort statuses;
    private final AccountPolicy accountPolicy;

    public UserQueryHandler(UserRepositoryPort userReadPort, UserStatusRepositoryPort statuses,
                            AccountPolicy accountPolicy) {
        this.userReadPort = userReadPort;
        this.statuses = statuses;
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

    /** Le compte tel qu'il est stocké, {@code null} s'il n'existe pas (un compte supprimé reste servi, {@code DELETED}). */
    @QueryHandler
    public User handle(UserQuery.GetUserQuery query) {
        return userReadPort.findById(query.userId()).orElse(null);
    }

    /** Le statut public tel qu'il est stocké, {@code null} sans statut (compte inconnu ou supprimé). */
    @QueryHandler
    public UserStatus handle(UserQuery.GetUserStatusQuery query) {
        return statuses.find(query.userId()).orElse(null);
    }

    /** Les règles du compte en vigueur, communes à tous les joueurs. */
    @QueryHandler
    public AccountPolicy handle(UserQuery.GetAccountPolicyQuery query) {
        return accountPolicy;
    }

    @QueryHandler
    public Optional<User> handle(UserQuery.FindUserQuery query) {
        return userReadPort.findById(query.userId());
    }

    @QueryHandler
    public Optional<User> handle(UserQuery.FindUserByEmailQuery query) {
        return userReadPort.findByEmail(query.email());
    }
}
