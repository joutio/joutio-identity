package com.joutio.identity.application.aggregate;

import com.joutio.identity.application.entity.UserPremiumEntity;
import com.joutio.identity.application.entity.UserSuspensionEntity;
import com.joutio.identity.application.port.out.EmailClaimPort;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.BirthDateRules;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.PremiumRules;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.annotation.DeadlineHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.eventhandling.GenericEventMessage;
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
    private boolean staff;

    protected UserAggregate() {
    }

    @Override
    public UserIdentifier getId() {
        return userId;
    }

    /** Réserve l'email, unique parmi les comptes, puis inscrit le compte ; le compte système naît administrateur. */
    @CommandHandler
    public UserAggregate(UserCommand.RegisterUserCommand command, EmailClaimPort emailClaims) {
        boolean claimed = emailClaims.claim(command.email(), command.userId());
        if (!claimed) {
            throw new UserProblems.UserAlreadyExistsProblem(command.userId(), command.email().value());
        }
        Instant registeredAt = GenericEventMessage.clock.instant();
        AggregateLifecycle.apply(new UserEvent.UserRegisteredEvent(
                command.userId(),
                command.email(),
                command.provider(),
                registeredAt));
        if (JoutioConstants.SYSTEM_USER_ID.equals(command.userId().value())) {
            AggregateLifecycle.apply(new UserEvent.UserStaffGrantedEvent(
                    command.userId(),
                    command.userId(),
                    registeredAt));
        }
    }

    @CommandHandler
    public void handle(UserCommand.GrantStaffCommand command) {
        requireNotDeleted();
        if (staff) {
            return;
        }
        AggregateLifecycle.apply(new UserEvent.UserStaffGrantedEvent(
                userId, command.requestedBy(), GenericEventMessage.clock.instant()));
    }

    @CommandHandler
    public void handle(UserCommand.RevokeStaffCommand command) {
        requireNotSystemAccount();
        if (!staff) {
            return;
        }
        AggregateLifecycle.apply(new UserEvent.UserStaffRevokedEvent(
                userId, command.requestedBy(), GenericEventMessage.clock.instant()));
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
                GenericEventMessage.clock.instant()));
    }

    @CommandHandler
    public void handle(UserCommand.DeleteAccountCommand command, DeadlineManager deadlines) {
        requireNotSystemAccount();
        if (status == AccountStatus.DELETED) {
            return;
        }
        deadlines.cancelAllWithinScope(PremiumRules.EXPIRY_DEADLINE);

        AggregateLifecycle.apply(new UserEvent.UserAccountDeletedEvent(
                userId,
                command.deletionId(),
                GenericEventMessage.clock.instant()));
    }

    @CommandHandler
    public void handle(UserCommand.SuspendUserCommand command) {
        requireNotSystemAccount();
        requireNotDeleted();
        Instant suspendedAt = GenericEventMessage.clock.instant();
        requireNotSuspended(suspendedAt);

        AggregateLifecycle.apply(new UserEvent.UserSuspendedEvent(
                userId,
                email,
                command.suspensionId(),
                command.reason(),
                command.note(),
                command.requestedBy(),
                suspendedAt,
                command.term().endFrom(suspendedAt)));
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
                GenericEventMessage.clock.instant()));
    }

    /** Accorde le droit ; une échéance programme la deadline qui en fera un fait. */
    @CommandHandler
    public void handle(UserCommand.GrantPremiumCommand command, DeadlineManager deadlines) {
        requireNotSystemAccount();
        requireNotDeleted();
        if (premium(command.premiumId()) != null) {
            return;
        }
        Instant grantedAt = GenericEventMessage.clock.instant();
        requireNoActivePremium(grantedAt);
        Instant premiumUntil = command.term().endFrom(grantedAt);

        AggregateLifecycle.apply(new UserEvent.UserPremiumGrantedEvent(
                userId,
                command.premiumId(),
                command.source(),
                premiumUntil,
                command.requestedBy(),
                grantedAt));
        if (premiumUntil != null) {
            deadlines.schedule(premiumUntil, PremiumRules.EXPIRY_DEADLINE, command.premiumId());
        }
    }

    /** Retire le droit actif et annule sa deadline d'échéance. */
    @CommandHandler
    public void handle(UserCommand.RevokePremiumCommand command, DeadlineManager deadlines) {
        UserPremiumEntity premium = currentPremium();
        Instant revokedAt = GenericEventMessage.clock.instant();
        if (premium == null || !premium.isActive(revokedAt)) {
            return;
        }
        deadlines.cancelAllWithinScope(PremiumRules.EXPIRY_DEADLINE);

        AggregateLifecycle.apply(new UserEvent.UserPremiumRevokedEvent(
                userId,
                premium.getId(),
                command.note(),
                command.requestedBy(),
                revokedAt));
    }

    /**
     * Échéance d'un droit : le fait est émis à son {@code premiumUntil}, sauf si le droit a été retiré, est déjà échu ou
     * a disparu avec le compte.
     */
    @DeadlineHandler(deadlineName = PremiumRules.EXPIRY_DEADLINE)
    void expire(UserPremiumIdentifier premiumId) {
        UserPremiumEntity premium = premium(premiumId);
        if (premium == null || premium.ended() || premium.premiumUntil() == null) {
            return;
        }
        AggregateLifecycle.apply(new UserEvent.UserPremiumExpiredEvent(userId, premiumId, premium.premiumUntil()));
    }

    @CommandHandler
    public void handle(UserCommand.UpdateBirthDateCommand command) {
        requireNotSystemAccount();
        requireNotDeleted();
        Instant updatedAt = GenericEventMessage.clock.instant();
        LocalDate today = BirthDateRules.today(updatedAt);
        requireValidBirthDate(command.birthDate(), today);
        requireOldEnough(command.birthDate(), today);
        if (command.birthDate().equals(birthDate)) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.UserBirthDateUpdatedEvent(
                userId,
                command.birthDate(),
                command.requestedBy(),
                updatedAt));
    }

    @CommandHandler
    public void handle(UserCommand.AcceptTermsCommand command) {
        requireNotSystemAccount();
        requireNotDeleted();
        if (command.version().equals(termsVersion)) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.UserTermsAcceptedEvent(userId, command.version(), GenericEventMessage.clock.instant()));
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
    void on(UserEvent.UserPremiumExpiredEvent event) {
        premium(event.premiumId()).expire();
    }

    @EventSourcingHandler
    void on(UserEvent.UserStaffGrantedEvent event) {
        this.staff = true;
    }

    @EventSourcingHandler
    void on(UserEvent.UserStaffRevokedEvent event) {
        this.staff = false;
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
