package com.joutio.identity.domain.aggregate;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.entity.UserPremiumEntity;
import com.joutio.identity.domain.entity.UserSuspensionEntity;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.BirthDateRules;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.TermsRules;
import com.joutio.identity.domain.model.UserReportRules;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;
import org.jmolecules.ddd.types.AggregateRoot;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Le compte d'un joueur : inscription, providers liés, connexions, date de naissance, CGU, Premium, suspension,
 * suppression. Aucun credential : l'authentification est passwordless (code OTP email) ou sociale.
 */
@Aggregate
public class UserAggregate implements AggregateRoot<UserAggregate, UserIdentifier> {

    @AggregateIdentifier
    private UserIdentifier userId;
    private String email;
    private AccountStatus status;
    private final Set<SocialProvider> providers = new HashSet<>();
    private final Map<UserSuspensionIdentifier, UserSuspensionEntity> suspensions = new HashMap<>();
    private final Map<UserPremiumIdentifier, UserPremiumEntity> premiums = new HashMap<>();
    private UserSuspensionIdentifier currentSuspensionId;
    private UserPremiumIdentifier currentPremiumId;
    private LocalDate birthDate;
    private String termsVersion;

    protected UserAggregate() {
    }

    @Override
    public UserIdentifier getId() {
        return userId;
    }

    @CommandHandler
    public UserAggregate(UserCommand.RegisterUserCommand command) {
        requireEmail(command.userId(), command.email());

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
        requireSuspensionReason(command);
        requireNote(command.note());
        requireSuspensionPeriod(command.suspendedAt(), command.suspendedUntil());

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
        requireNote(command.note());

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
        requirePremiumSource(command.source());
        requirePremiumEnd(command.grantedAt(), command.premiumUntil());
        if (premiums.containsKey(command.premiumId())) {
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
        requirePremiumNote(command.note());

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
        String version = requireTermsVersion(command.version());
        if (version.equals(termsVersion)) {
            return;
        }

        AggregateLifecycle.apply(new UserEvent.UserTermsAcceptedEvent(userId, version, command.requestedAt()));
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
        this.suspensions.put(event.suspensionId(), new UserSuspensionEntity(event.suspensionId(), event.suspendedUntil()));
        this.currentSuspensionId = event.suspensionId();
    }

    @EventSourcingHandler
    void on(UserEvent.UserReinstatedEvent event) {
        this.status = AccountStatus.ACTIVE;
        this.suspensions.get(event.suspensionId()).reinstate(event.reinstatedAt());
    }

    @EventSourcingHandler
    void on(UserEvent.UserPremiumGrantedEvent event) {
        this.premiums.put(event.premiumId(), new UserPremiumEntity(event.premiumId(), event.premiumUntil()));
        this.currentPremiumId = event.premiumId();
    }

    @EventSourcingHandler
    void on(UserEvent.UserPremiumRevokedEvent event) {
        this.premiums.get(event.premiumId()).revoke(event.revokedAt());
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
        this.currentSuspensionId = null;
        this.currentPremiumId = null;
        this.birthDate = null;
        this.termsVersion = null;
    }

    // ── Validations ──

    private static void requireEmail(UserIdentifier userId, String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new UserProblems.InvalidEmailFormatProblem(userId.value(), email);
        }
    }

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

    private UserSuspensionEntity currentSuspension() {
        if (currentSuspensionId == null) {
            return null;
        }
        return suspensions.get(currentSuspensionId);
    }

    private UserPremiumEntity currentPremium() {
        if (currentPremiumId == null) {
            return null;
        }
        return premiums.get(currentPremiumId);
    }

    private void requireSuspensionReason(UserCommand.SuspendUserCommand command) {
        if (command.reason() == null) {
            throw new UserProblems.InvalidSuspensionProblem(userId, "A suspension reason is required");
        }
    }

    private void requireNote(String note) {
        UserReportRules.noteViolation(note).ifPresent(detail -> {
            throw new UserProblems.InvalidSuspensionProblem(userId, detail);
        });
    }

    private void requireSuspensionPeriod(Instant suspendedAt, Instant until) {
        UserReportRules.suspensionViolation(suspendedAt, until).ifPresent(detail -> {
            throw new UserProblems.InvalidSuspensionProblem(userId, detail);
        });
    }

    private void requirePremiumSource(PremiumSource source) {
        if (source == null) {
            throw new UserProblems.InvalidPremiumGrantProblem(userId, "A source is required");
        }
    }

    private void requirePremiumEnd(Instant grantedAt, Instant until) {
        if (until != null && !until.isAfter(grantedAt)) {
            throw new UserProblems.InvalidPremiumGrantProblem(userId, "The premium end must be in the future");
        }
    }

    private void requirePremiumNote(String note) {
        UserReportRules.noteViolation(note).ifPresent(detail -> {
            throw new UserProblems.InvalidPremiumGrantProblem(userId, detail);
        });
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

    /** La version acceptée, sans espaces autour ; vide ou trop longue → problème. */
    private String requireTermsVersion(String version) {
        if (version == null) {
            throw new UserProblems.InvalidTermsVersionProblem(userId);
        }
        String trimmed = version.trim();
        if (trimmed.isEmpty() || trimmed.length() > TermsRules.MAX_VERSION_LENGTH) {
            throw new UserProblems.InvalidTermsVersionProblem(userId);
        }
        return trimmed;
    }

}
