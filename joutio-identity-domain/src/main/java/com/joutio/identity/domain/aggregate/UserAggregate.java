package com.joutio.identity.domain.aggregate;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.BirthDateProblems;
import com.joutio.identity.domain.exception.PremiumProblems;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.exception.UserReportProblems;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.model.BirthDateRules;
import com.joutio.identity.domain.model.PremiumRules;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserPremium;
import com.joutio.identity.domain.model.UserReportRules;
import com.joutio.identity.domain.model.UserSuspension;
import com.joutio.identity.domain.port.out.EmailClaimPort;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Le compte d'un joueur ({@code userId}) : inscription, providers liés, connexions, date de naissance, CGU, Premium,
 * suspension, suppression. Son état est le record {@link User} ; chaque événement le porte entier, à la version de
 * l'événement ({@link #nextVersion()}).
 *
 * <p>Aucun credential : l'authentification est passwordless (code OTP email) ou sociale (provider OIDC).</p>
 */
@Aggregate
public class UserAggregate {

    @AggregateIdentifier
    private String userId;

    private User user;

    // Constructeur par défaut requis par Axon
    protected UserAggregate() {
    }

    @CommandHandler
    public UserAggregate(UserCommand.RegisterUserCommand command, EmailClaimPort emailClaimPort) {
        validateRegistration(command.userId(), command.email(), emailClaimPort);
        register(command.userId(), command.email(), null);
    }

    @CommandHandler
    public UserAggregate(UserCommand.RegisterUserWithSocialCommand command, EmailClaimPort emailClaimPort) {
        validateProvider(command.userId(), command.provider());
        validateRegistration(command.userId(), command.email(), emailClaimPort);
        register(command.userId(), command.email(), command.provider());
    }

    @CommandHandler
    public void handle(UserCommand.LinkSocialProviderCommand command) {
        validateProvider(command.userId(), command.provider());
        if (user.linkedSocialAccounts().contains(command.provider())) {
            return;
        }
        Set<SocialProvider> providers = new HashSet<>(user.linkedSocialAccounts());
        providers.add(command.provider());
        AggregateLifecycle.apply(new UserEvent.SocialProviderLinkedEvent(userId, command.provider(), Instant.now(),
                next(user.withLinkedSocialAccounts(providers))));
    }

    @CommandHandler
    public void handle(UserCommand.RecordUserLoginCommand command) {
        AggregateLifecycle.apply(new UserEvent.UserLoggedInEvent(userId, Instant.now(), next(user)));
    }

    @CommandHandler
    public void handle(UserCommand.DeleteAccountCommand command, EmailClaimPort emailClaimPort) {
        if (JoutioConstants.SYSTEM_USER_ID.equals(userId)) {
            throw new UserReportProblems.SystemAccountNotSuspendableProblem(userId);
        }
        if (user.status() == AccountStatus.DELETED) {
            return;
        }
        if (user.email() != null) {
            emailClaimPort.release(user.email(), userId);
        }
        AggregateLifecycle.apply(new UserEvent.UserAccountDeletedEvent(userId, command.deletionId(),
                command.deletedAt(), next(user.deleted())));
    }

    @CommandHandler
    public void handle(UserCommand.SuspendUserCommand command) {
        if (JoutioConstants.SYSTEM_USER_ID.equals(userId)) {
            throw new UserReportProblems.SystemAccountNotSuspendableProblem(userId);
        }
        if (AccountStatusRules.isSuspended(user.status(), suspendedUntil(), command.suspendedAt())) {
            throw new UserReportProblems.AlreadySuspendedProblem(userId);
        }
        if (command.reason() == null) {
            throw new UserReportProblems.InvalidSuspensionProblem(userId, "A suspension reason is required");
        }
        UserReportRules.noteViolation(command.note())
                .or(() -> UserReportRules.suspensionViolation(command.suspendedAt(), command.suspendedUntil()))
                .ifPresent(detail -> {
                    throw new UserReportProblems.InvalidSuspensionProblem(userId, detail);
                });
        String suspensionId = UUID.randomUUID().toString();
        UserSuspension suspension = new UserSuspension(suspensionId, command.reason(), command.note(),
                command.requestedBy(), command.suspendedAt(), command.suspendedUntil(), null, null, null, null);
        AggregateLifecycle.apply(new UserEvent.UserSuspendedEvent(userId, user.email(), suspensionId,
                command.reason(), command.note(), command.requestedBy(), command.suspendedAt(),
                command.suspendedUntil(), next(user.withStatus(AccountStatus.SUSPENDED, suspension))));
    }

    @CommandHandler
    public void handle(UserCommand.ReinstateUserCommand command) {
        if (user.status() != AccountStatus.SUSPENDED) {
            return;
        }
        UserReportRules.noteViolation(command.note()).ifPresent(detail -> {
            throw new UserReportProblems.InvalidSuspensionProblem(userId, detail);
        });
        UserSuspension suspension = user.suspension();
        UserSuspension reinstated = suspension == null ? null : suspension.reinstated(command.reinstatedAt(),
                command.requestedBy(), command.reason(), command.note());
        AggregateLifecycle.apply(new UserEvent.UserReinstatedEvent(userId, user.email(),
                suspension == null ? null : suspension.suspensionId(), command.reason(), command.note(),
                command.requestedBy(), command.reinstatedAt(), next(user.withStatus(AccountStatus.ACTIVE, reinstated))));
    }

    @CommandHandler
    public void handle(UserCommand.GrantPremiumCommand command) {
        if (user.status() == AccountStatus.DELETED || JoutioConstants.SYSTEM_USER_ID.equals(userId)) {
            throw new PremiumProblems.PremiumNotGrantableProblem(userId);
        }
        if (command.source() == null || command.grantedAt() == null) {
            throw new PremiumProblems.InvalidPremiumGrantProblem(userId, "A source and a grant date are required");
        }
        if (command.premiumUntil() != null && !command.premiumUntil().isAfter(command.grantedAt())) {
            throw new PremiumProblems.InvalidPremiumGrantProblem(userId, "The premium end must be in the future");
        }
        UserPremium premium = user.premium();
        if (PremiumRules.isActive(premium, command.grantedAt())
                && premium.source() == command.source()
                && Objects.equals(premium.premiumUntil(), command.premiumUntil())) {
            return;
        }
        AggregateLifecycle.apply(new UserEvent.UserPremiumGrantedEvent(userId, command.source(),
                command.premiumUntil(), command.requestedBy(), command.grantedAt(),
                next(user.withPremium(new UserPremium(command.source(), command.premiumUntil(),
                        command.requestedBy(), command.grantedAt())))));
    }

    @CommandHandler
    public void handle(UserCommand.RevokePremiumCommand command) {
        if (!PremiumRules.isActive(user.premium(), command.revokedAt())) {
            return;
        }
        UserReportRules.noteViolation(command.note()).ifPresent(detail -> {
            throw new PremiumProblems.InvalidPremiumGrantProblem(userId, detail);
        });
        AggregateLifecycle.apply(new UserEvent.UserPremiumRevokedEvent(userId, user.premium().source(),
                command.note(), command.requestedBy(), command.revokedAt(), next(user.withPremium(null))));
    }

    @CommandHandler
    public void handle(UserCommand.SetBirthDateCommand command) {
        if (user.status() == AccountStatus.DELETED || JoutioConstants.SYSTEM_USER_ID.equals(userId)) {
            throw new BirthDateProblems.BirthDateNotEditableProblem(userId);
        }
        Instant requestedAt = command.requestedAt() == null ? Instant.now() : command.requestedAt();
        LocalDate today = BirthDateRules.today(requestedAt);
        BirthDateRules.violation(command.birthDate(), today).ifPresent(detail -> {
            throw new BirthDateProblems.InvalidBirthDateProblem(userId, detail);
        });
        if (!BirthDateRules.oldEnough(command.birthDate(), today)) {
            throw new BirthDateProblems.UnderageProblem(userId);
        }
        if (command.birthDate().equals(user.birthDate())) {
            return;
        }
        AggregateLifecycle.apply(new UserEvent.UserBirthDateSetEvent(userId, command.birthDate(),
                command.requestedBy(), requestedAt, next(user.withBirthDate(command.birthDate()))));
    }

    /** Acceptation des CGU : version non vide (32 caractères au plus), refusée sur un compte supprimé ou système. */
    @CommandHandler
    public void handle(UserCommand.AcceptTermsCommand command) {
        if (user.status() == AccountStatus.DELETED || JoutioConstants.SYSTEM_USER_ID.equals(userId)) {
            throw new BirthDateProblems.TermsNotAcceptableProblem(userId);
        }
        String version = command.version() == null ? "" : command.version().trim();
        if (version.isEmpty() || version.length() > 32) {
            throw new BirthDateProblems.TermsNotAcceptableProblem(userId);
        }
        if (version.equals(user.termsVersion())) {
            return;
        }
        Instant acceptedAt = command.requestedAt() == null ? Instant.now() : command.requestedAt();
        AggregateLifecycle.apply(new UserEvent.UserTermsAcceptedEvent(userId, version, acceptedAt,
                next(user.withTermsAccepted(version, acceptedAt))));
    }

    /** L'état est le compte porté par l'événement. */
    @EventSourcingHandler
    void on(UserEvent event) {
        this.userId = event.userId();
        this.user = event.user();
    }

    private void register(String userId, String email, SocialProvider provider) {
        Instant now = Instant.now();
        AggregateLifecycle.apply(new UserEvent.UserRegisteredEvent(userId, email, provider, now,
                next(new User(userId, email, provider == null ? Set.of() : Set.of(provider), now))));
    }

    /** Le compte {@code changed}, à la version de l'événement qui le porte. */
    private static User next(User changed) {
        return changed.withVersion(nextVersion());
    }

    /** Séquence du prochain événement : la version qu'il porte, quel que soit l'historique. */
    private static long nextVersion() {
        Long current = AggregateLifecycle.getVersion();
        return current == null ? 0 : current + 1;
    }

    private Instant suspendedUntil() {
        return user.suspension() == null ? null : user.suspension().suspendedUntil();
    }

    private void validateProvider(String userId, SocialProvider provider) {
        if (provider == null) {
            throw new UserProblems.SocialProviderMissingProblem(userId);
        }
    }

    private void validateRegistration(String userId, String email, EmailClaimPort emailClaimPort) {
        if (email == null || email.trim().isEmpty()) {
            throw new UserProblems.InvalidEmailFormatProblem(userId, email);
        }
        if (!email.contains("@")) {
            throw new UserProblems.InvalidEmailFormatProblem(userId, email);
        }
        if (!emailClaimPort.claim(email, userId)) {
            throw new UserProblems.UserAlreadyExistsProblem(userId, email);
        }
    }
}
