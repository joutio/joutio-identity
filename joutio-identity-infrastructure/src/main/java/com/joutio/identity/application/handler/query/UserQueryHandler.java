package com.joutio.identity.application.handler.query;

import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.query.AccountPolicy;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserEntitlements;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserStatus;
import org.axonframework.queryhandling.QueryHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Lectures du compte : chaque requête tire son résultat du compte tenu par la projection. */
@Component
public class UserQueryHandler {

    private final UserRepositoryPort users;
    private final AccountPolicy accountPolicy;

    public UserQueryHandler(UserRepositoryPort users, AccountPolicy accountPolicy) {
        this.users = users;
        this.accountPolicy = accountPolicy;
    }

    /** Le compte vu par son joueur, {@code null} s'il n'existe pas (un compte supprimé reste servi, {@code DELETED}). */
    @QueryHandler
    public @Nullable UserAccount handle(UserQuery.GetUserQuery query) {
        return users.findById(query.userId()).map(UserAccount::of).orElse(null);
    }

    /** {@code null} sans statut : compte inconnu ou supprimé. */
    @QueryHandler
    public @Nullable UserStatus handle(UserQuery.GetUserStatusQuery query) {
        return users.findById(query.userId())
                .filter(user -> user.status() != AccountStatus.DELETED)
                .map(UserStatus::of)
                .orElse(null);
    }

    @QueryHandler
    public AccountPolicy handle(UserQuery.GetAccountPolicyQuery query) {
        return accountPolicy;
    }

    @QueryHandler
    public UserEntitlements handle(UserQuery.GetUserEntitlementsQuery query) {
        User user = users.findById(query.userId())
                .orElseThrow(() -> new UserProblems.UserNotFoundProblem(query.userId()));
        return UserEntitlements.of(user, Instant.now());
    }
}
