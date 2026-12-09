package com.joutio.identity.domain.command;

import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

/** Commandes du compte. L'appelant fournit les instants et les identifiants générés : l'agrégat reste déterministe. */
public sealed interface UserCommand {

    UserIdentifier userId();

    /**
     * Inscription, sociale si {@code provider} est renseigné. L'unicité de l'email est réservée par l'appelant avant
     * l'envoi ({@code EmailClaimPort}).
     */
    record RegisterUserCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            String email,
            @Nullable SocialProvider provider,
            Instant registeredAt
    ) implements UserCommand {
    }

    /** Liaison d'un provider social ; sans effet s'il est déjà lié. */
    record LinkSocialProviderCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            SocialProvider provider,
            Instant linkedAt
    ) implements UserCommand {
    }

    /** Suppression définitive ; sans effet sur un compte déjà supprimé. */
    record DeleteAccountCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            AccountDeletionIdentifier deletionId,
            Instant deletedAt
    ) implements UserCommand {
    }

    /** Suspension décidée par l'administration. {@code suspendedUntil} nul = suspension définitive. */
    record SuspendUserCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            UserSuspensionIdentifier suspensionId,
            UserSuspensionReason reason,
            @Nullable String note,
            UserIdentifier requestedBy,
            @Nullable Instant suspendedUntil,
            Instant suspendedAt
    ) implements UserCommand {
    }

    /** Réintégration ; sans effet si le compte n'est pas suspendu. */
    record ReinstateUserCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            SuspensionReinstatementReason reason,
            @Nullable String note,
            UserIdentifier requestedBy,
            Instant reinstatedAt
    ) implements UserCommand {
    }

    /** Accorde ou remplace le droit Premium. {@code premiumUntil} nul = sans échéance ; un droit identique actif n'émet rien. */
    record GrantPremiumCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            UserPremiumIdentifier premiumId,
            PremiumSource source,
            @Nullable Instant premiumUntil,
            UserIdentifier requestedBy,
            Instant grantedAt
    ) implements UserCommand {
    }

    /** Retire le droit Premium ; sans effet si aucun droit n'est actif. */
    record RevokePremiumCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            @Nullable String note,
            UserIdentifier requestedBy,
            Instant revokedAt
    ) implements UserCommand {
    }

    /** Date de naissance ; {@code requestedAt} fixe le jour de référence du calcul d'âge. Une date identique n'émet rien. */
    record UpdateBirthDateCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            LocalDate birthDate,
            UserIdentifier requestedBy,
            Instant requestedAt
    ) implements UserCommand {
    }

    /** Acceptation d'une version des CGU ; la version déjà acceptée n'émet rien. */
    record AcceptTermsCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            String version,
            Instant requestedAt
    ) implements UserCommand {
    }
}
