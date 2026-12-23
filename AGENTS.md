# AGENTS.md — joutio-identity

**IdP** de la plateforme et source de vérité du **compte** : serveur d'autorisation OIDC, connexion
sans mot de passe (OTP par email) ou sociale (Google, Facebook) et ses actions requises (date de naissance, CGU), statut
de compte et suspension, signalements de joueurs, droit **Premium**. Package `com.joutio.identity`,
base `joutio_identity`, port local 8085.

Lire : `../../AGENTS.md`, [`docs/backend/`](../../docs/backend/hexagonal.md), le
[contexte compte](../../docs/architecture.md#identité-compte-et-droits). Aucun pseudonyme ici : le
profil vit dans `joutio-player`.

## Périmètre

- **Seul service à garder du REST** (OIDC et API d'authentification). Sans UI hébergée, sauf la
  page `/sign-in` des outils techniques.
- Service au [standard](../../docs/backend/standard-service.md) (ADR 0004). Agrégats, à l'état minimal de leurs
  invariants (jamais le record servi), événements en faits (seulement ce qui change) :
  - `UserAggregate` (`UserIdentifier`) : inscription, providers liés, date de naissance, CGU, Premium, suspension,
    suppression. Historiques en entités, dans des `List` de la racine (la dernière est la courante) :
    `UserSuspensionEntity` (`UserSuspensionIdentifier`) et `UserPremiumEntity` (`UserPremiumIdentifier`). Les
    connexions ne sont pas des faits du compte (la présence vit dans player) ;
  - `UserReportThreadAggregate` (`UserReportThreadIdentifier.between(cible, signalant)`) : un fil par paire,
    signalements en `UserReportEntity` dans une `List` de la racine, un seul `OPEN` à la fois.
- Value objects (`domain/model`), qui se valident à la construction : `EmailAddress` (sans espaces, en minuscules,
  seule normalisation de l'email du service), `TermsVersion` (32 caractères), `ModerationNote` (500,
  `urn:joutio:moderation:noteEmpty|noteTooLong`), `ReportComment` (500), `UserReportReasons` (au moins une). Les
  agrégats ne gardent que les règles de permission et de transition. Sérialisés par leur valeur (jmolecules-jackson) :
  le JSON ne change pas.
- Les commandes du joueur (inscription, liaison sociale, date de naissance, CGU, suppression) ne portent pas d'instant :
  le handler le fixe (`GenericEventMessage.clock`). Les commandes de la console (suspension, réintégration, Premium,
  staff) portent encore le leur ; toutes portent les identifiants (`suspensionId`, `premiumId`, `deletionId`)
  préparés par l'appelant.
  L'unicité de l'email : le handler d'inscription de `UserAggregate` reçoit `EmailClaimPort` (`@AggregatePort`, table
  `email_claim`) et réserve l'email dans la transaction de la commande ; un échec l'annule. Les services
  d'authentification et le seed envoient les commandes par le `CommandGateway`.
- Aucune dépendance sortante vers un autre service.

## Authentification

```text
Web     POST /api/auth/web/request-login-code {email} → 202 (anti-énumération)
        POST /api/auth/web/login-with-code {email, code} → 200 SignIn (+ cookie AUTH_TX si GRANTED)
        GET  /api/auth/web/sign-ins/{id} → SignIn ; PUT …/sign-ins/{id}/birth-date {birthDate} | /terms {version} → SignIn
        POST /api/auth/web/resume (session AUTH_TX) → SignIn ; session fermée tant que des actions restent
        GET  /oauth2/authorize (session trouvée) → code ; POST /oauth2/token + code_verifier → jetons
        GET  /api/auth/web/start-google-login | start-facebook-login → 302 vers l'app (?signInId=… si des actions restent)
        POST /api/auth/web/logout → 204
Mobile  POST /api/auth/mobile/request-login-code | login-with-code → SignIn (+ tokens si GRANTED)
        POST /api/auth/mobile/login-with-google {idToken} | login-with-facebook {idToken,nonce} (iOS) ou {accessToken} (Android)
        GET  /api/auth/mobile/sign-ins/{id} ; PUT …/sign-ins/{id}/birth-date | /terms → SignIn (+ tokens si GRANTED)
        POST /api/auth/mobile/resume {refreshToken} → SignIn : reprise après un refresh refusé en interaction_required
        POST /oauth2/token (refresh_token, rotation) ; POST /api/auth/mobile/logout {refreshToken} → 204
Outils  POST /api/auth/tools/login-with-code {email, code} → 204 + cookie AUTH_TX (page /sign-in, sans actions joueur)
OIDC    /oauth2/{authorize,token,jwks,revoke,introspect}, /.well-known/openid-configuration, /connect/logout

SignIn = {status: GRANTED|ACTIONS_REQUIRED, userId, email, signInId?, actions: [BIRTH_DATE|TERMS], termsVersion?}
```

- La première connexion **crée le compte**. L'API web ne renvoie jamais de JWT ; le mobile reçoit
  les jetons directement (grant `urn:joutio:native`, sessions dans `oauth2_authorization`).
- **Connexion** (concept du domaine, `SignInRules.decide(SignInAccount, AccountPolicy, now)`) : `REFUSED` (compte
  supprimé ou suspendu), `ACTIONS_REQUIRED` (`RequiredAction` : `BIRTH_DATE` si le compte est créé depuis
  `birthDateRequiredSince` sans date, `TERMS` si la version acceptée n'est pas celle en vigueur) ou `GRANTED`. Les
  actions requises suivent le standard des actions requises à la connexion (Keycloak, Epic, Azure AD B2C) : une
  connexion en attente (`SignIn`, table `sign_in`, TTL 15 min, `SignInService`) n'émet ni session ni jeton ; chaque
  action est une commande du compte, et la dernière admet le joueur. La règle s'applique aussi à l'émission de
  chaque jeton (`SignInTokenGenerator`) : compte refusé → `invalid_grant account_suspended` ; actions requises pour
  un client joueur → `interaction_required` (le client reprend par `resume`). Les clients outils
  (`app.security.tool-clients`) ne sont pas soumis aux actions du joueur. Le BFF ne bloque plus rien.
- Le jeton se décide sur le read model : après une commande du compte (inscription, action de connexion), identity
  attend que `user-projection` l'ait reflétée (`ProjectedUserCommands`, pattern d'Axon : abonnement à
  `GetUserQuery` ouvert avant la commande, première valeur qui vérifie la condition, 5 s max).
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
  - `404` connexion en attente inconnue, expirée ou d'un autre canal (`urn:joutio:identity:signInNotFound`) ;
  - `400` CGU acceptées qui ne sont plus en vigueur (`urn:joutio:identity:termsVersionOutdated`, version courante) ;
  - `422` email Facebook manquant ;
  - `503` fournisseur social indisponible.
- **JWT** (`JwtTokenCustomizer`) : `sub`, `email`, `user_email`, `user_id`, `roles`, `aud`
  (optionnel), **sans claim `name`**. Rôles (`Roles.forUser`) :
  - `ROLE_USER` pour tous ;
  - `ROLE_ADMIN` pour un compte staff (read model du compte, `User.staff`) ; un compte pas encore projeté n'a que
    `ROLE_USER`.

## Règles métier

- **Compte système** (`JoutioConstants.SYSTEM_USER_ID`) : unique, admin et bot, sans credential,
  non connectable, seedé par `DataSeeder`. Jamais suspendable ni Premium.
- **Date de naissance** (`UpdateBirthDateCommand`) : 15 ans minimum (`urn:joutio:identity:underage`),
  privée.
- **CGU** (`AcceptTermsCommand`) : idempotent, version et date projetées. Identity compare avec la version en
  vigueur (`AccountPolicy`) à la connexion ; le client n'en sait que ce que `SignIn` lui demande.
- **Suspension** (`SuspendUserCommand`, `ReinstateUserCommand`) :
  - décision exclusivement admin, double suspension refusée, réintégration idempotente ;
  - une échéance passée vaut actif à la lecture (`AccountStatusRules`), avant même que
    `SuspensionExpirySweeper` (`SuspensionExpiryService`) réintègre ;
  - à la suspension : sessions (`AccessRevocationAdapter`, seul `JdbcTemplate` du service : tables du framework)
    `AUTH_TX` et autorisations OAuth2 supprimées, connexion refusée (`SignInRules`), refresh refusé
    (`invalid_grant account_suspended`), email envoyé (la note reste interne).
- **Premium** (`GrantPremiumCommand`, `RevokePremiumCommand`) :
  - `premiumUntil` nul = sans échéance ;
  - `PremiumSource` ∈ `MANUAL|APP_STORE|PLAY|WEB` (seul `MANUAL` est émis aujourd'hui) ;
  - un droit à la fois : `GrantPremiumCommand` pendant un droit actif → `PremiumAlreadyActiveProblem`
    (`urn:joutio:identity:premiumAlreadyActive`) ; le renvoi du même `premiumId` est sans effet ; Revoke idempotent ;
  - **échéance** : un droit accordé avec `premiumUntil` programme la deadline `PremiumRules.EXPIRY_DEADLINE` du compte
    (db-scheduler, persistée au-delà de 5 min) ; à l'échéance, `UserPremiumExpiredEvent(userId, premiumId, expiredAt =
    premiumUntil)`, sans effet si le droit a été retiré entre-temps. Le retrait et la suppression du compte annulent
    la deadline. Les autres services recopient le plan sur ce fait, sans évaluer d'échéance ;
  - historique gardé : un droit retiré ou échu reste dans `user_premium`, avec l'auteur et la note de retrait ;
  - Premium effectif (`PremiumRules`) : droit actif, faux si le compte est suspendu ; `ROLE_ADMIN` ne donne pas le
    Premium (2026-11-20 : concepts dissociés).
- **Rôle d'administrateur** (staff, fait d'identity à l'image du Premium, 2026-12-20) : `GrantStaffCommand` →
  `UserStaffGrantedEvent(userId, grantedBy, grantedAt)`, `RevokeStaffCommand` → `UserStaffRevokedEvent`, idempotentes ;
  compte supprimé refusé à l'octroi, compte système protégé au retrait. Le compte système naît staff (à son
  inscription). `JOUTIO_ADMIN_EMAILS` n'amorce que les faits : `StaffBootstrapHandler` (groupe `staff-bootstrap`,
  `@DisallowReplay`) nomme, au nom du compte système, un compte qui s'inscrit avec une adresse listée ; ensuite la
  console nomme et retire. Les services recopient le fait côté commande pour juger des droits.
- **Suppression de compte** (`DeleteAccountCommand`, code OTP dédié) → `UserAccountDeletedEvent` (compte
  anonymisé, `DELETED`). `UserProjection` nettoie d'abord (`AccountDeletionCleanupService`) : email libéré, codes,
  connexions en attente, accès, signalements, effacement de l'event store (compte, fils de signalements), audit sans donnée personnelle.
- **Signalements** (`ReportUserCommand`, `ResolveUserReportCommand`) : snapshot du pseudonyme (pas
  de l'avatar, combinaison de traits prédéfinis), contexte `PROFILE|GAME`. Pas d'auto-suspension.

## Contrats (`joutio-identity-domain`)

- Identifiants (`domain/identifier`) : `UserIdentifier`, `SignInIdentifier`, `UserReportThreadIdentifier`, `UserReportIdentifier`,
  `AccountDeletionIdentifier`, `GameIdentifier` ; `UserSuspensionIdentifier` et `UserPremiumIdentifier` pour les
  entités du compte.
- Événements `UserEvent` (scellés, faits) :
  - `UserRegisteredEvent(userId, email, provider, createdAt)` → player (création du profil) ;
  - `SocialProviderLinkedEvent`, `UserBirthDateUpdatedEvent`, `UserTermsAcceptedEvent` ;
  - `UserPremiumGranted/Revoked/ExpiredEvent` → theme (plan du joueur, côté commande et requêtes de l'atelier) ;
  - `UserStaffGranted/RevokedEvent` → services qui jugent des droits d'administration côté commande ;
  - `UserSuspendedEvent` → notification (inbox), BFF (push), révocation des accès ; `UserReinstatedEvent` ;
  - `UserAccountDeletedEvent(userId, deletionId, deletedAt)` → tous les services concernés.
- `UserReportEvent` : `UserReportedEvent`, `UserReportReviewedEvent`.
- Erreurs : `UserProblems` (dont `userDeleted`, `invalidTermsVersion`, `termsVersionOutdated`, `signInNotFound`, `systemAccountProtected` pour tout refus sur
  le compte système, `accountSuspended` avec `suspendedUntil` et le motif), `UserReportProblems`.
- Requêtes `UserQuery.*` :
  - ressources ([ADR 0002](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md)) : `GetUserQuery`,
    `GetUserStatusQuery`, voir [Lectures](#lectures) ;
  - `WatchAccountQuery(userId)`, veille du fil du BFF : aucune valeur initiale, puis le `UserAccount` à chaque
    changement ;
  - console (`UserAdminQueryHandler`) : `GetAdminUserPageQuery(SearchRequest)` → `SearchResponse<AdminUser>`
    (filtres `userId` `EQUALS`/`IN` — ids trouvés par pseudonyme chez player —, `email` `CONTAINS`, `status`,
    `openReports`/`totalReports` `GREATER_THAN` 0 ; tris `createdAt` par défaut décroissant, `lastReportedAt`,
    `openReports`), `GetAdminUserDetailQuery` → `AdminUserDetail` (compte, historiques des suspensions et des droits Premium, signalements reçus) ;
  - `UserReportQuery.GetUserReportStatsQuery` → `UserReportStats`.

## Lectures

Une projection par agrégat ; la requête façonne le résultat. `User` (`@QueryModel`) est le compte complet, historiques
et notes internes compris, construit par `User.apply(event, séquence)` ; chaque audience en reçoit sa part.

| Projection (groupe) | Tables | Lectures |
|---|---|---|
| `UserProjection` (`user-projection`) | `user_entry` (compte supprimé gardé, anonymisé, `DELETED` ; `status` en texte et `suspended_until` pour la console et le balayeur ; compteurs de signalements), `user_suspension`, `user_premium` (historiques) | `GetUserQuery` → `UserAccount.of(User)` (suspension et Premium en cours, sans note ni auteur), puis le compte entier à chaque changement (aussi poussé à `WatchAccountQuery`) : écrans du BFF et `ProjectedUserCommands`. `GetUserStatusQuery` → `UserStatus.of(User)`, `null` si supprimé, lecture ponctuelle (pages de partage du BFF). Les deux sont à la séquence du compte, qui peut sauter. Console : catalogue `AdminUser`, dossier `AdminUserDetail` (historiques complets) |
| `UserReportProjection` (`user-report-projection`) | `user_report` | dossier de la console ; tient les compteurs `open_reports`, `total_reports`, `last_reported_at` du compte signalé |

Persistance : entités `*JpaEntity` (historiques en `@OneToMany` mis à jour en place par le mapper), méthodes dérivées
seulement (`DerivedQueriesTest`), recherche du SDK. Migration `V3` : compteurs, historiques, suppression de
`user_status` ; `V4` : rôle d'administrateur (`staff`) ; `V5` : instantané d'un signalement sans avatar ; `V6` :
connexions en attente (`sign_in`).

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
| `app.authorization-server.issuer`, `.audience`, `.admin-emails` | issuer public, `aud`, adresses qui amorcent le rôle staff à l'inscription (`JOUTIO_ADMIN_EMAILS`) |
| `app.mail.api-key`, `.from`, `.base-url` | envoi des OTP par Resend |
| `app.auth.dev-fixed-code` | code OTP fixe, profil `local` et E2E seulement |
| `app.auth.load-test.email-domain`, `.code` | joueurs synthétiques des tests de charge (vide = désactivé ; piloté par `stress-test/bin/campaign.sh`) |
| `app.auth.mobile.client-id`, `.google-client-id`, `.facebook-app-id` | client public mobile, audiences Google et Facebook |
| `app.security.login-page-uri`, `.tool-clients`, `.oauth2.success-redirect-uri`, `.cors.allowed-origins`, `.session.cookie-*` | redirections, CORS, cookie |
| `spring.security.oauth2.authorizationserver.client.{web,mobile}.token` | access `PT1H`, refresh `P365D`, rotation |
| `joutio.account-suspension.sweep-interval-ms` | balayeur des suspensions échues (60 s) |
| `joutio.account.birth-date-required-since`, `.terms-version` | date de naissance exigée des comptes créés depuis, CGU en vigueur (value object `AccountPolicy` du domaine, jugé par `SignInRules` ; `JOUTIO_BIRTH_DATE_REQUIRED_SINCE`, `JOUTIO_TERMS_VERSION`) |

## Commandes

```bash
mvn -q -pl joutio-identity-domain test
mvn -pl joutio-identity-infrastructure test
```

## Pièges

- Le seeder OIDC ne met pas à jour un client existant : supprimer sa ligne
  `oauth2_registered_client`, puis redémarrer.
- Domaine d'envoi Resend non vérifié : l'OTP échoue en `403`, alors que l'API répond `202`.
  Vérifier les logs (`Failed to send login code`).
