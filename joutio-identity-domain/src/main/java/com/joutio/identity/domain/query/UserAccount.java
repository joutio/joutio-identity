package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

/**
 * Le compte vu par son joueur ({@code GetUserQuery}, ressource {@code account}, filtre d'accès du BFF), tiré du compte
 * complet ({@link #of(User)}) : la suspension et le droit Premium en cours, sans note interne ni auteur. Puis
 * {@link UserAccountEvent}.
 *
 * @param version séquence du dernier fait du compte
 */
@QueryModel
public record UserAccount(
        UserIdentifier userId,
        EmailAddress email,
        Set<SocialProvider> linkedSocialAccounts,
        Instant createdAt,
        AccountStatus status,
        @Nullable Suspension suspension,
        @Nullable Premium premium,
        @Nullable LocalDate birthDate,
        @Nullable TermsVersion termsVersion,
        @Nullable Instant termsAcceptedAt,
        long version
) {

    public UserAccount {
        linkedSocialAccounts = Set.copyOf(linkedSocialAccounts);
    }

    /** La suspension en cours. {@code suspendedUntil} nul : définitive. */
    public record Suspension(
            UserSuspensionIdentifier suspensionId,
            UserSuspensionReason reason,
            Instant suspendedAt,
            @Nullable Instant suspendedUntil
    ) {
    }

    /** Le droit Premium en cours, jugé échu à l'heure du lecteur. {@code premiumUntil} nul : sans échéance. */
    public record Premium(
            UserPremiumIdentifier premiumId,
            PremiumSource source,
            @Nullable Instant premiumUntil,
            Instant grantedAt
    ) {
    }

    public static UserAccount of(User user) {
        return new UserAccount(
                user.userId(),
                user.email(),
                user.linkedSocialAccounts(),
                user.createdAt(),
                user.status(),
                suspension(user.currentSuspension()),
                premium(user.currentPremium()),
                user.birthDate(),
                user.termsVersion(),
                user.termsAcceptedAt(),
                user.version());
    }

    private static @Nullable Suspension suspension(@Nullable UserSuspension suspension) {
        if (suspension == null) {
            return null;
        }
        return new Suspension(suspension.suspensionId(), suspension.reason(), suspension.suspendedAt(),
                suspension.suspendedUntil());
    }

    private static @Nullable Premium premium(@Nullable UserPremium premium) {
        if (premium == null) {
            return null;
        }
        return new Premium(premium.premiumId(), premium.source(), premium.premiumUntil(), premium.grantedAt());
    }
}
