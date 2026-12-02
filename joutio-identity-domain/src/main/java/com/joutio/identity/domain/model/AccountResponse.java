package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Le compte du joueur en ressource privée ({@link com.joutio.identity.domain.query.UserQuery.GetAccountQuery}, lue par
 * lui seul) : e-mail, statut, droit Premium, date de naissance et CGU. Émis entier par la
 * projection à chaque écriture. Le droit Premium effectif se lit avec l'heure du lecteur ({@code premiumUntil}).
 *
 * @param birthDate         date de naissance ({@code AAAA-MM-JJ}), {@code null} tant qu'elle n'est pas renseignée
 * @param birthDateRequired la date doit être renseignée avant de jouer (compte récent sans date)
 * @param termsVersion      version des CGU en vigueur à accepter, {@code null} si aucune
 * @param termsUpToDate     le joueur a accepté la version en vigueur
 * @param version           séquence du dernier événement de l'agrégat appliqué
 */
public record AccountResponse(
        String userId,
        String email,
        AccountStatus status,
        @Nullable Instant suspendedUntil,
        @Nullable PremiumSource premiumSource,
        @Nullable Instant premiumUntil,
        @Nullable String birthDate,
        boolean birthDateRequired,
        @Nullable String termsVersion,
        boolean termsUpToDate,
        long version
) {

    public static AccountResponse of(User user, AccountPolicy policy) {
        UserSuspension suspension = user.status() == AccountStatus.SUSPENDED ? user.suspension() : null;
        UserPremium premium = user.premium();
        return new AccountResponse(
                user.userId(),
                user.email(),
                user.status(),
                suspension == null ? null : suspension.suspendedUntil(),
                premium == null ? null : premium.source(),
                premium == null ? null : premium.premiumUntil(),
                user.birthDate() == null ? null : user.birthDate().toString(),
                BirthDateRules.required(user, policy.birthDateRequiredSince()),
                policy.requiredTermsVersion(),
                policy.termsUpToDate(user.termsVersion()),
                user.version());
    }
}
