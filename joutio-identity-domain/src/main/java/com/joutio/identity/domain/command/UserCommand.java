package com.joutio.identity.domain.command;

import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

/** Commandes du compte. L'appelant fournit les instants et les identifiants générés : l'agrégat reste déterministe. */
public sealed interface UserCommand {

    UserIdentifier userId();

    /**
     * Inscription, sociale si {@code provider} est renseigné ; refusée si l'email est déjà réservé
     * ({@code EmailClaimPort}, {@code UserAlreadyExistsProblem}).
     */
    @Command
    record RegisterUserCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            EmailAddress email,
            @Nullable SocialProvider provider,
            Instant registeredAt
    ) implements UserCommand {
    }

    /** Liaison d'un provider social ; sans effet s'il est déjà lié. */
    @Command
    record LinkSocialProviderCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            SocialProvider provider,
            Instant linkedAt
    ) implements UserCommand {
    }

    /** Suppression définitive ; sans effet sur un compte déjà supprimé. */
    @Command
    record DeleteAccountCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            AccountDeletionIdentifier deletionId,
            Instant deletedAt
    ) implements UserCommand {
    }

    /** Suspension décidée par l'administration. {@code suspendedUntil} nul = suspension définitive. */
    @Command
    record SuspendUserCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            UserSuspensionIdentifier suspensionId,
            UserSuspensionReason reason,
            @Nullable ModerationNote note,
            UserIdentifier requestedBy,
            @Nullable Instant suspendedUntil,
            Instant suspendedAt
    ) implements UserCommand {
    }

    /** Réintégration ; sans effet si le compte n'est pas suspendu. */
    @Command
    record ReinstateUserCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            SuspensionReinstatementReason reason,
            @Nullable ModerationNote note,
            UserIdentifier requestedBy,
            Instant reinstatedAt
    ) implements UserCommand {
    }

    /** Accorde ou remplace le droit Premium. {@code premiumUntil} nul = sans échéance ; un droit identique actif n'émet rien. */
    @Command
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
    @Command
    record RevokePremiumCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            @Nullable ModerationNote note,
            UserIdentifier requestedBy,
            Instant revokedAt
    ) implements UserCommand {
    }

    /** Date de naissance ; {@code requestedAt} fixe le jour de référence du calcul d'âge. Une date identique n'émet rien. */
    @Command
    record UpdateBirthDateCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            LocalDate birthDate,
            UserIdentifier requestedBy,
            Instant requestedAt
    ) implements UserCommand {
    }

    /** Acceptation d'une version des CGU ; la version déjà acceptée n'émet rien. */
    @Command
    record AcceptTermsCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            TermsVersion version,
            Instant requestedAt
    ) implements UserCommand {
    }
}
