package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.AdminUserFilter;

import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;

import java.util.List;

public interface UserQuery {

    record UserSearchQuery(SearchRequest request) implements UserQuery {}

    record UserExistsByIdQuery(String userId) implements UserQuery {}

    record UserExistsByEmailQuery(String email) implements UserQuery {}

    /**
     * Le compte en ressource ({@link com.joutio.identity.domain.model.UserResponse}), puis sa valeur entière à
     * chaque écriture, émise par la projection (statut supprimé compris).
     */
    record GetUserQuery(String userId) implements UserQuery {}

    /**
     * Le compte privé du joueur ({@link com.joutio.identity.domain.model.AccountResponse}), puis sa valeur entière à
     * chaque écriture, émise par la projection ; rien après la suppression.
     */
    record GetAccountQuery(String userId) implements UserQuery {}

    /**
     * Le statut public d'un joueur ({@link com.joutio.identity.domain.model.PlayerStatusResponse} : suspendu, Premium),
     * puis sa valeur entière à chaque écriture du compte.
     */
    record GetPlayerStatusQuery(String userId) implements UserQuery {}

    record FindUserQuery(String userId) implements UserQuery {}

    record FindUserByEmailQuery(String email) implements UserQuery {}

    /** Résolution en lot (recherche admin, enrichissements). */
    record GetUsersByIdsQuery(List<String> userIds) implements UserQuery {}

    record GetUserEntitlementsQuery(String userId) implements UserQuery {}

    /** Catalogue des comptes de la console → {@code AdminUserPage}, du plus récent au plus ancien. */
    record GetAdminUserPageQuery(AdminUserFilter filter, int page, int size) implements UserQuery {}

    /** Dossier d'un joueur dans la console → {@code AdminUserDetailResponse}. */
    record GetAdminUserDetailQuery(String userId) implements UserQuery {}
}
