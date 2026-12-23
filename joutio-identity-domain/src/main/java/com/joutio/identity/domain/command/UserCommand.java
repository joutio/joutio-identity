package com.joutio.identity.domain.command;

import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.ModerationTerm;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * Commandes du compte. L'appelant fournit les identifiants générés ; l'inscription, la liaison d'un fournisseur, la
 * date de naissance, les CGU et la suppression ne portent aucun instant : le handler date le fait
 * ({@code GenericEventMessage.clock}). Les commandes de la console portent encore le leur.
 */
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
            @Nullable SocialProvider provider
    ) implements UserCommand {
    }

    /** Liaison d'un provider social ; sans effet s'il est déjà lié. */
    @Command
    record LinkSocialProviderCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            SocialProvider provider
    ) implements UserCommand {
    }

    /** Suppression définitive ; sans effet sur un compte déjà supprimé. */
    @Command
    record DeleteAccountCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            AccountDeletionIdentifier deletionId
    ) implements UserCommand {
    }

    /** Suspension décidée par l'administration, pour une durée ({@code term} sans durée = définitive). */
    @Command
    record SuspendUserCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            UserSuspensionIdentifier suspensionId,
            UserSuspensionReason reason,
            @Nullable ModerationNote note,
            UserIdentifier requestedBy,
            ModerationTerm term
    ) implements UserCommand {
    }

    /** Réintégration ; sans effet si le compte n'est pas suspendu. */
    @Command
    record ReinstateUserCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            SuspensionReinstatementReason reason,
            @Nullable ModerationNote note,
            UserIdentifier requestedBy
    ) implements UserCommand {
    }

    /** Accorde le droit Premium pour une durée ({@code term} sans durée = sans échéance) ; un droit déjà accordé n'émet rien. */
    @Command
    record GrantPremiumCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            UserPremiumIdentifier premiumId,
            PremiumSource source,
            ModerationTerm term,
            UserIdentifier requestedBy
    ) implements UserCommand {
    }

    /** Retire le droit Premium ; sans effet si aucun droit n'est actif. */
    @Command
    record RevokePremiumCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            @Nullable ModerationNote note,
            UserIdentifier requestedBy
    ) implements UserCommand {
    }

    /**
     * Nomme le compte administrateur de Joutio (console, modération) : un fait que les services recopient côté commande
     * pour juger des droits. Sans effet sur un compte déjà staff.
     */
    @Command
    record GrantStaffCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            UserIdentifier requestedBy
    ) implements UserCommand {
    }

    /** Retire le rôle d'administrateur ; sans effet sur un compte qui ne l'a pas. Le compte système le garde. */
    @Command
    record RevokeStaffCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            UserIdentifier requestedBy
    ) implements UserCommand {
    }

    /** Date de naissance ; l'âge se juge au jour de l'horloge du handler. Une date identique n'émet rien. */
    @Command
    record UpdateBirthDateCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            LocalDate birthDate,
            UserIdentifier requestedBy
    ) implements UserCommand {
    }

    /** Acceptation d'une version des CGU ; la version déjà acceptée n'émet rien. */
    @Command
    record AcceptTermsCommand(
            @TargetAggregateIdentifier UserIdentifier userId,
            TermsVersion version
    ) implements UserCommand {
    }
}
