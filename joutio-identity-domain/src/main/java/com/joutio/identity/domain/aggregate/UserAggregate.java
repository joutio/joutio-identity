package com.joutio.identity.domain.aggregate;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.entity.UserPremiumEntity;
import com.joutio.identity.domain.entity.UserSuspensionEntity;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.BirthDateRules;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.port.out.EmailClaimPort;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Le compte d'un joueur : inscription, providers liés, date de naissance, CGU, Premium, suspension,
 * suppression. Aucun credential : l'authentification est passwordless (code OTP email) ou sociale.
 */
@Aggregate
public class UserAggregate implements AggregateRoot<UserAggregate, UserIdentifier> {

    @AggregateIdentifier
    private UserIdentifier userId;
    private EmailAddress email;
    private AccountStatus status;
    private final Set<SocialProvider> providers = new HashSet<>();
    private final List<UserSuspensionEntity> suspensions = new ArrayList<>();
    private final List<UserPremiumEntity> premiums = new ArrayList<>();
    private LocalDate birthDate;
    private TermsVersion termsVersion;

    protected UserAggregate() {
    }

    @Override
    public UserIdentifier getId() {
        return userId;
    }

    /** Réserve l'email, unique parmi les comptes, puis inscrit le compte. */
    @CommandHandler
    public UserAggregate(UserCommand.RegisterUserCommand command, EmailClaimPort emailClaims) {
        boolean claimed = emailClaims.claim(command.email(), command.userId());
        if (!claimed) {
            throw new UserProblems.UserAlreadyExistsProblem(command.userId(), command.email().value());
        }
        AggregateLifecycle.apply(new UserEvent.UserRegisteredEvent(
                command.userId(),
                command.email(),
                command.provider(),
                command.registeredAt()));
    }

    @CommandHandler
    public void handle(UserCommand.LinkSocialProviderCommand command) {
        requireNotDeleted();
        if (providers.contains(command.provider())) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.SocialProviderLinkedEvent(
                userId,
                command.provider(),
                command.linkedAt()));
    }

    @CommandHandler
    public void handle(UserCommand.DeleteAccountCommand command) {
        requireNotSystemAccount();
        if (status == AccountStatus.DELETED) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.UserAccountDeletedEvent(
                userId,
                command.deletionId(),
                command.deletedAt()));
    }

    @CommandHandler
    public void handle(UserCommand.SuspendUserCommand command) {
        requireNotSystemAccount();
        requireNotDeleted();
        requireNotSuspended(command.suspendedAt());
        requireSuspensionEnd(command.suspendedAt(), command.suspendedUntil());

        AggregateLifecycle.apply(new UserEvent.UserSuspendedEvent(
                userId,
                email,
                command.suspensionId(),
                command.reason(),
                command.note(),
                command.requestedBy(),
                command.suspendedAt(),
                command.suspendedUntil()));
    }

    @CommandHandler
    public void handle(UserCommand.ReinstateUserCommand command) {
        UserSuspensionEntity suspension = currentSuspension();
        if (suspension == null || suspension.isReinstated()) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.UserReinstatedEvent(
                userId,
                email,
                suspension.getId(),
                command.reason(),
                command.note(),
                command.requestedBy(),
                command.reinstatedAt()));
    }

    @CommandHandler
    public void handle(UserCommand.GrantPremiumCommand command) {
        requireNotSystemAccount();
        requireNotDeleted();
        requirePremiumEnd(command.grantedAt(), command.premiumUntil());
        if (premium(command.premiumId()) != null) {
            return;
        }
        requireNoActivePremium(command.grantedAt());

        AggregateLifecycle.apply(new UserEvent.UserPremiumGrantedEvent(
                userId,
                command.premiumId(),
                command.source(),
                command.premiumUntil(),
                command.requestedBy(),
                command.grantedAt()));
    }

    @CommandHandler
    public void handle(UserCommand.RevokePremiumCommand command) {
        UserPremiumEntity premium = currentPremium();
        if (premium == null || !premium.isActive(command.revokedAt())) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.UserPremiumRevokedEvent(
                userId,
                premium.getId(),
                command.note(),
                command.requestedBy(),
                command.revokedAt()));
    }

    @CommandHandler
    public void handle(UserCommand.UpdateBirthDateCommand command) {
        requireNotSystemAccount();
        requireNotDeleted();
        LocalDate today = BirthDateRules.today(command.requestedAt());
        requireValidBirthDate(command.birthDate(), today);
        requireOldEnough(command.birthDate(), today);
        if (command.birthDate().equals(birthDate)) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.UserBirthDateUpdatedEvent(
                userId,
                command.birthDate(),
                command.requestedBy(),
                command.requestedAt()));
    }

    @CommandHandler
    public void handle(UserCommand.AcceptTermsCommand command) {
        requireNotSystemAccount();
        requireNotDeleted();
        if (command.version().equals(termsVersion)) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.UserTermsAcceptedEvent(userId, command.version(), command.requestedAt()));
    }

    @EventSourcingHandler
    void on(UserEvent.UserRegisteredEvent event) {
        this.userId = event.userId();
        this.email = event.email();
        this.status = AccountStatus.ACTIVE;
        if (event.provider() != null) {
            this.providers.add(event.provider());
        }
    }

    @EventSourcingHandler
    void on(UserEvent.SocialProviderLinkedEvent event) {
        this.providers.add(event.provider());
    }

    @EventSourcingHandler
    void on(UserEvent.UserSuspendedEvent event) {
        this.status = AccountStatus.SUSPENDED;
        this.suspensions.add(new UserSuspensionEntity(event.suspensionId(), event.suspendedUntil()));
    }

    @EventSourcingHandler
    void on(UserEvent.UserReinstatedEvent event) {
        this.status = AccountStatus.ACTIVE;
        currentSuspension().reinstate(event.reinstatedAt());
    }

    @EventSourcingHandler
    void on(UserEvent.UserPremiumGrantedEvent event) {
        this.premiums.add(new UserPremiumEntity(event.premiumId(), event.premiumUntil()));
    }

    @EventSourcingHandler
    void on(UserEvent.UserPremiumRevokedEvent event) {
        premium(event.premiumId()).revoke(event.revokedAt());
    }

    @EventSourcingHandler
    void on(UserEvent.UserBirthDateUpdatedEvent event) {
        this.birthDate = event.birthDate();
    }

    @EventSourcingHandler
    void on(UserEvent.UserTermsAcceptedEvent event) {
        this.termsVersion = event.version();
    }

    @EventSourcingHandler
    void on(UserEvent.UserAccountDeletedEvent event) {
        this.status = AccountStatus.DELETED;
        this.email = null;
        this.providers.clear();
        this.suspensions.clear();
        this.premiums.clear();
        this.birthDate = null;
        this.termsVersion = null;
    }

    // ── Validations ──

    private void requireNotSystemAccount() {
        if (JoutioConstants.SYSTEM_USER_ID.equals(userId.value())) {
            throw new UserProblems.SystemAccountProtectedProblem(userId);
        }
    }

    private void requireNotDeleted() {
        if (status == AccountStatus.DELETED) {
            throw new UserProblems.UserDeletedProblem(userId);
        }
    }

    private void requireNotSuspended(Instant at) {
        UserSuspensionEntity suspension = currentSuspension();
        if (suspension != null && suspension.isEffective(at)) {
            throw new UserProblems.AlreadySuspendedProblem(userId);
        }
    }

    private void requireNoActivePremium(Instant at) {
        UserPremiumEntity premium = currentPremium();
        if (premium != null && premium.isActive(at)) {
            throw new UserProblems.PremiumAlreadyActiveProblem(userId);
        }
    }

    /** La dernière suspension, levée ou non ; {@code null} si le compte n'a jamais été suspendu. */
    private @Nullable UserSuspensionEntity currentSuspension() {
        if (suspensions.isEmpty()) {
            return null;
        }
        return suspensions.getLast();
    }

    /** Le dernier droit accordé, retiré ou non ; {@code null} si le compte n'en a jamais eu. */
    private @Nullable UserPremiumEntity currentPremium() {
        if (premiums.isEmpty()) {
            return null;
        }
        return premiums.getLast();
    }

    private @Nullable UserPremiumEntity premium(UserPremiumIdentifier premiumId) {
        for (UserPremiumEntity premium : premiums) {
            if (premium.getId().equals(premiumId)) {
                return premium;
            }
        }
        return null;
    }

    private void requireSuspensionEnd(Instant suspendedAt, @Nullable Instant until) {
        if (until != null && !until.isAfter(suspendedAt)) {
            throw new UserProblems.InvalidSuspensionProblem(userId, "Suspension end must be in the future");
        }
    }

    private void requirePremiumEnd(Instant grantedAt, Instant until) {
        if (until != null && !until.isAfter(grantedAt)) {
            throw new UserProblems.InvalidPremiumGrantProblem(userId, "The premium end must be in the future");
        }
    }

    private void requireValidBirthDate(LocalDate date, LocalDate today) {
        BirthDateRules.violation(date, today).ifPresent(detail -> {
            throw new UserProblems.InvalidBirthDateProblem(userId, detail);
        });
    }

    private void requireOldEnough(LocalDate date, LocalDate today) {
        if (!BirthDateRules.oldEnough(date, today)) {
            throw new UserProblems.UnderageProblem(userId);
        }
    }

}
