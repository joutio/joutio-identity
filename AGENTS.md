# AGENTS.md — joutio-identity

**IdP** de la plateforme et source de vérité du **compte** : serveur d'autorisation OIDC, connexion
sans mot de passe (OTP par email) ou sociale (Google, Facebook), date de naissance, CGU, statut
de compte et suspension, signalements de joueurs, droit **Premium**. Package `com.joutio.identity`,
base `joutio_identity`, port local 8085.

Lire : `../../AGENTS.md`, [`docs/backend/`](../../docs/backend/hexagonal.md), le
[contexte compte](../../docs/architecture.md#identité-compte-et-droits). Aucun pseudonyme ici : le
profil vit dans `joutio-player`.

## Périmètre

- **Seul service à garder du REST** (OIDC et API d'authentification). Sans UI hébergée, sauf la
  page `/sign-in` des outils techniques.
- Agrégats (chaque événement d'un agrégat servi porte l'**état entier** après le changement, à la version de son
  événement, `AggregateLifecycle.getVersion()`) :
  - `UserAggregate` (`userId`) : inscription, providers liés, connexions, date de naissance, CGU, Premium,
    suspension, suppression. État = record `User`, porté par chaque `UserEvent` (`user()`) ;
  - `UserStatusAggregate` (`status:<userId>`) : statut public (`UserStatus` : statut, échéance de suspension,
    Premium et son échéance, jamais le motif ni l'origine du droit). Nourri par `UserStatusPolicy`
    (`@DisallowReplay`, sans état) sur l'inscription, la suspension, la réintégration (balayeur compris), le Premium
    accordé ou retiré et la suppression : `RecordUserRegistration/Suspension/Reinstatement/PremiumCommand`
    (idempotentes, chacune nomme sa source : la séquence de l'événement du compte, `accountVersion`) →
    `UserStatusChangedEvent` (état entier) ; `DeleteUserStatusCommand` → `UserStatusDeletedEvent`, `markDeleted()` ;
  - `UserReportThreadAggregate` : un fil par paire signalé × signalant, un seul `OPEN` à la fois.
- Aucune dépendance sortante vers un autre service.

## Authentification

```text
Web     POST /api/auth/web/request-login-code {email} → 202 (anti-énumération)
        POST /api/auth/web/login-with-code {email, code} → 200 {userId,email} + cookie AUTH_TX
        GET  /oauth2/authorize (session trouvée) → code ; POST /oauth2/token + code_verifier → jetons
        GET  /api/auth/web/start-google-login | start-facebook-login → 302 ; POST /api/auth/web/logout → 204
Mobile  POST /api/auth/mobile/request-login-code | login-with-code → {userId,email,accessToken,refreshToken,tokenType,expiresIn}
        POST /api/auth/mobile/login-with-google {idToken} | login-with-facebook {idToken,nonce} (iOS) ou {accessToken} (Android)
        POST /oauth2/token (refresh_token, rotation) ; POST /api/auth/mobile/logout {refreshToken} → 204
OIDC    /oauth2/{authorize,token,jwks,revoke,introspect}, /.well-known/openid-configuration, /connect/logout
```

- La première connexion **crée le compte**. L'API web ne renvoie jamais de JWT ; le mobile reçoit
  les jetons directement (grant `urn:joutio:native`, sessions dans `oauth2_authorization`).
- Avant d'émettre la session d'un compte tout juste créé (OTP, Google, Facebook), identity attend
  que `user-projection` l'ait écrit dans `user_entry` (`RegisteredUserWaiter`, 5 s max) : sinon le
  BFF rejetterait la première requête comme celle d'un compte supprimé.
- Une API d'auth **orientée action** (`request-login-code`, `login-with-code`…), assumée pour la
  lisibilité.
- Sans session sur `/oauth2/authorize` :
  - clients joueurs (`web`, `mobile`) → redirection vers la connexion de l'app
    (`app.security.login-page-uri`) ;
  - outils (`app.security.tool-clients` : `console`, `grafana`, `argocd`, `swagger`) → page
    `/sign-in` (OTP ou Google), puis `/sign-in/continue`.
- Facebook sans email → refus, le client propose l'OTP.
- Erreurs `ProblemDetail` :
  - `401` code ou jeton social invalide ;
  - `403` compte suspendu (`suspendedUntil`) ;
  - `422` email Facebook manquant ;
  - `503` fournisseur social indisponible.
- **JWT** (`JwtTokenCustomizer`) : `sub`, `email`, `user_email`, `user_id`, `roles`, `aud`
  (optionnel), **sans claim `name`**. Rôles (`Roles.forUser`) :
  - `ROLE_USER` pour tous ;
  - `ROLE_ADMIN` pour le compte système et `app.authorization-server.admin-emails`.

## Règles métier

- **Compte système** (`JoutioConstants.SYSTEM_USER_ID`) : unique, admin et bot, sans credential,
  non connectable, seedé par `DataSeeder`. Jamais suspendable ni Premium.
- **Date de naissance** (`SetBirthDateCommand`) : 15 ans minimum (`urn:joutio:identity:underage`),
  privée.
- **CGU** (`AcceptTermsCommand`) : idempotent, version et date projetées. La comparaison avec la
  version en vigueur (`GetAccountPolicyQuery`) est faite par le client, comme la date de naissance exigée.
- **Suspension** (`SuspendUserCommand`, `ReinstateUserCommand`) :
  - décision exclusivement admin, double suspension refusée, réintégration idempotente ;
  - une échéance passée vaut actif à la lecture (`AccountStatusRules`), avant même que
    `SuspensionExpirySweeper` réintègre ;
  - à la suspension : sessions `AUTH_TX` et autorisations OAuth2 supprimées, OTP, social et refresh
    refusés (`invalid_grant account_suspended`), email envoyé (la note reste interne).
- **Premium** (`GrantPremiumCommand`, `RevokePremiumCommand`) :
  - `premiumUntil` nul = sans échéance ;
  - `PremiumSource` ∈ `MANUAL|APP_STORE|PLAY|WEB` (seul `MANUAL` est émis aujourd'hui) ;
  - Grant idempotent sur un droit identique, Revoke idempotent ;
  - `GetUserEntitlementsQuery` → `premium` = droit actif, faux si le compte est suspendu (`PremiumRules`) ;
    `ROLE_ADMIN` ne donne pas le Premium (2026-11-20 : concepts dissociés).
- **Suppression de compte** (`DeleteAccountCommand`, code OTP dédié) → `UserAccountDeletedEvent` (compte
  anonymisé, `DELETED`), nettoyage des sessions, effacement de l'event store (compte, fils de signalements) ; le
  statut public est supprimé puis `status:<userId>` effacé (`UserStatusProjection`).
- **Signalements** (`ReportUserCommand`, `ResolveUserReportCommand`) : snapshot du pseudonyme et
  de l'avatar, contexte `PROFILE|GAME`. Pas d'auto-suspension.

## Contrats (`joutio-identity-domain`)

- Événements `UserEvent` (scellés), chacun avec le compte entier `user` en dernier champ :
  - `UserRegisteredEvent` → player (création du profil), statut public ;
  - `UserLoggedInEvent` (le compte ne change pas, sa version avance) ;
  - `SocialProviderLinkedEvent`, `UserBirthDateSetEvent`, `UserTermsAcceptedEvent` ;
  - `UserPremiumGranted/RevokedEvent` → statut public ;
  - `UserSuspendedEvent` → notification (inbox), BFF (push), révocation des accès, statut public ;
  - `UserReinstatedEvent` → statut public ;
  - `UserAccountDeletedEvent` → tous les services concernés.
- `UserStatusEvent` (scellés) : `UserStatusChangedEvent(userId, userStatus, accountVersion, changedAt)`,
  `UserStatusDeletedEvent(userId, deletedAt)`. `UserReportEvent` : `UserReportedEvent`, `UserReportReviewedEvent`.
- Requêtes `UserQuery.*` :
  - ressources ([ADR 0002](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md), avenant du
    2026-12-03), voir [Read models et ressources](#read-models-et-ressources) : `GetUserQuery`, `GetUserStatusQuery` ;
  - `GetAccountPolicyQuery()` → `AccountPolicy` (CGU en vigueur, date depuis laquelle la date de naissance est
    exigée), commune à tous les joueurs ;
  - `FindUserQuery`, `FindUserByEmailQuery` ;
  - `GetUserEntitlementsQuery` : droits d'un joueur (Premium, suspension prioritaire), lus par le BFF quand il prépare
    une commande qui en dépend ;
  - `UserSearchQuery`, avec les filtres admin `status` (suspension effective) et `reported` ;
  - console (`UserAdminQueryHandler`, une requête par lecture, jointe par identity ; avenant du 2026-12-02 de
    l'[ADR 0002](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-02--administration)) :
    `GetAdminUserPageQuery(AdminUserFilter)` (catalogue : id exact, fragment d'e-mail, ids trouvés par pseudonyme chez
    player, statut effectif, signalés) et `UserReportQuery.GetReportedUserPageQuery` → `AdminUserPage` (lignes
    `AdminUserResponse` : compte et compteurs de signalements), `GetAdminUserDetailQuery` → `AdminUserDetailResponse`
    (compte sans date de naissance, signalements reçus avec leur `threadId`) ;
  - `UserReportQuery.*`.

## Read models et ressources

Le `@QueryHandler` renvoie le record du domaine tel qu'il est stocké, `null` s'il n'existe pas ; la projection émet
ensuite chaque événement du domaine en `EventEnvelope` (version = séquence).

| Projection (groupe) | Table | Ressource |
|---|---|---|
| `UserProjection` (`user-projection`) | `user_entry` (compte supprimé gardé, anonymisé, `DELETED`) | `GetUserQuery(userId)` → `User`, puis `UserEvent` : ressource privée `account` (le joueur seul) et filtre d'accès du BFF (`Accounts`, `CurrentUserExistsFilter`) |
| `UserStatusProjection` (`user-status-projection`) | `user_status` (ligne effacée avec le compte) | `GetUserStatusQuery(userId)` → `UserStatus`, `null` sans statut (compte inconnu ou supprimé), puis `UserStatusEvent` : ressource publique `user-status` |
| `UserReportProjection` | `user_report` | lectures admin |

## Multi-instance

- Sessions Spring Session JDBC (cookie `AUTH_TX`).
- Codes OTP en base : hash BCrypt, TTL, tentatives, usage unique.
- Codes, jetons et consentements OAuth2 en JDBC.
- Clients OAuth2 déclarés par `spring.security.oauth2.authorizationserver.client.*`, en mémoire :
  identiques sur chaque pod, et un rollout suffit à les mettre à jour.
- Clé de signature partagée par `JOUTIO_IDENTITY_JWK` (`app.jwk.jwk-set`) ; clé éphémère en profil
  `local` seulement.

## Configuration

| Propriété | Rôle |
|---|---|
| `app.authorization-server.issuer`, `.audience`, `.admin-emails` | issuer public, `aud`, admins (`JOUTIO_ADMIN_EMAILS`) |
| `app.mail.api-key`, `.from`, `.base-url` | envoi des OTP par Resend |
| `app.auth.dev-fixed-code` | code OTP fixe, profil `local` et E2E seulement |
| `app.auth.load-test.email-domain`, `.code` | joueurs synthétiques des tests de charge (vide = désactivé ; piloté par `stress-test/bin/campaign.sh`) |
| `app.auth.mobile.client-id`, `.google-client-id`, `.facebook-app-id` | client public mobile, audiences Google et Facebook |
| `app.security.login-page-uri`, `.tool-clients`, `.oauth2.success-redirect-uri`, `.cors.allowed-origins`, `.session.cookie-*` | redirections, CORS, cookie |
| `spring.security.oauth2.authorizationserver.client.{web,mobile}.token` | access `PT1H`, refresh `P365D`, rotation |
| `joutio.account-suspension.sweep-interval-ms` | balayeur des suspensions échues (60 s) |
| `joutio.account.birth-date-required-since`, `.terms-version` | date de naissance exigée des comptes créés depuis, CGU en vigueur (`AccountPolicy`, `JOUTIO_BIRTH_DATE_REQUIRED_SINCE`, `JOUTIO_TERMS_VERSION`) |

## Commandes

```bash
mvn -q -pl joutio-identity-domain test
mvn -pl joutio-identity-infrastructure test
```

## Pièges

- Le compte servi au joueur (`account`) est le record `User` entier : il porte aussi la note interne de suspension,
  son auteur et l'auteur du Premium.

- Le seeder OIDC ne met pas à jour un client existant : supprimer sa ligne
  `oauth2_registered_client`, puis redémarrer.
- Domaine d'envoi Resend non vérifié : l'OTP échoue en `403`, alors que l'API répond `202`.
  Vérifier les logs (`Failed to send login code`).
