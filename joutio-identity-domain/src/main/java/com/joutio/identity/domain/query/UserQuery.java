package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.AdminUserFilter;

import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;

import java.util.List;

public interface UserQuery {

    record UserSearchQuery(SearchRequest request) implements UserQuery {}

    record UserExistsByIdQuery(String userId) implements UserQuery {}

    record UserExistsByEmailQuery(String email) implements UserQuery {}

    /**
     * Le compte tel qu'il est stocké ({@link com.joutio.identity.domain.model.User}, {@code null} s'il n'existe pas ;
     * un compte supprimé reste servi, anonymisé, au statut {@code DELETED}), puis chaque {@code UserEvent} en
     * {@code EventEnvelope}. Ressource privée {@code account} (lue par le joueur seul) et filtre d'accès du BFF.
     */
    record GetUserQuery(String userId) implements UserQuery {}

    /**
     * Le statut public d'un compte ({@link com.joutio.identity.domain.model.UserStatus}, {@code null} sans statut :
     * compte inconnu ou supprimé), puis chaque {@code UserStatusEvent} en {@code EventEnvelope}. Ressource
     * {@code user-status}.
     */
    record GetUserStatusQuery(String userId) implements UserQuery {}

    /**
     * Les règles du compte en vigueur ({@link com.joutio.identity.domain.model.AccountPolicy} : CGU à accepter, date
     * de naissance exigée), communes à tous les joueurs ; le client juge le compte avec elles.
     */
    record GetAccountPolicyQuery() implements UserQuery {}

    record FindUserQuery(String userId) implements UserQuery {}

    record FindUserByEmailQuery(String email) implements UserQuery {}

    record GetUserEntitlementsQuery(String userId) implements UserQuery {}

    /** Catalogue des comptes de la console → {@code AdminUserPage}, du plus récent au plus ancien. */
    record GetAdminUserPageQuery(AdminUserFilter filter, int page, int size) implements UserQuery {}

    /** Dossier d'un joueur dans la console → {@code AdminUserDetailResponse}. */
    record GetAdminUserDetailQuery(String userId) implements UserQuery {}
}
