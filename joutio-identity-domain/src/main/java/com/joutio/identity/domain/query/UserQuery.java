package com.joutio.identity.domain.query;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;

/** Requêtes du compte. */
public interface UserQuery {

    /**
     * Le compte vu par son joueur ({@link UserAccount}, {@code null} s'il n'existe pas ; un compte supprimé reste servi,
     * {@code DELETED}), puis chaque {@link UserAccountEvent} en {@code EventEnvelope}. Ressource privée {@code account}
     * et filtre d'accès du BFF.
     */
    record GetUserQuery(UserIdentifier userId) implements UserQuery {
    }

    /**
     * Le statut public ({@link UserStatus}, lu depuis le compte, {@code null} pour un compte inconnu ou supprimé), puis
     * chaque {@link UserStatusEvent} en {@code EventEnvelope}. Ressource {@code user-status}.
     */
    record GetUserStatusQuery(UserIdentifier userId) implements UserQuery {
    }

    /** Les règles du compte en vigueur ({@link AccountPolicy}), communes à tous les joueurs. */
    record GetAccountPolicyQuery() implements UserQuery {
    }

    /** Les droits effectifs d'un compte ({@link UserEntitlements}). */
    record GetUserEntitlementsQuery(UserIdentifier userId) implements UserQuery {
    }

    /**
     * Le catalogue des comptes de la console ({@code SearchResponse<AdminUser>}), par la recherche du SDK. Filtres :
     * {@code userId} ({@code EQUALS}, {@code IN}), {@code email} ({@code CONTAINS}), {@code status},
     * {@code openReports} et {@code totalReports} ({@code GREATER_THAN} 0 : les signalés). Tris : {@code createdAt}
     * (défaut, plus récents d'abord), {@code lastReportedAt}, {@code openReports}.
     */
    record GetAdminUserPageQuery(SearchRequest request) implements UserQuery {
    }

    /** Le dossier d'un joueur dans la console ({@link AdminUserDetail}). */
    record GetAdminUserDetailQuery(UserIdentifier userId) implements UserQuery {
    }
}
