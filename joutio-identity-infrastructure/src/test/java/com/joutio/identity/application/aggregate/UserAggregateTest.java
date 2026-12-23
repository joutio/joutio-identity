package com.joutio.identity.application.aggregate;

import com.joutio.identity.application.port.out.EmailClaimPort;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.ModerationTerm;
import com.joutio.identity.domain.model.PremiumRules;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

class UserAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final UserIdentifier ADMIN = new UserIdentifier("admin-1");
    private static final UserIdentifier SYSTEM = new UserIdentifier(JoutioConstants.SYSTEM_USER_ID);
    private static final UserSuspensionIdentifier SUSPENSION = new UserSuspensionIdentifier("suspension-1");
    private static final UserPremiumIdentifier PREMIUM = new UserPremiumIdentifier("premium-1");
    private static final UserPremiumIdentifier NEXT_PREMIUM = new UserPremiumIdentifier("premium-2");
    private static final EmailAddress EMAIL = new EmailAddress("user@joutio.dev");
    private static final ModerationNote NOTE = new ModerationNote("note");
    private static final Duration HOUR = Duration.ofHours(1);

    private final AggregateTestFixture<UserAggregate> fixture = new AggregateTestFixture<>(UserAggregate.class);
    private final Set<EmailAddress> claimedEmails = new HashSet<>();

    UserAggregateTest() {
        EmailClaimPort emailClaims = new EmailClaimPort() {
            @Override
            public boolean claim(EmailAddress email, UserIdentifier userId) {
                return claimedEmails.add(email);
            }

            @Override
            public void release(EmailAddress email, UserIdentifier userId) {
                claimedEmails.remove(email);
            }
        };
        fixture.registerInjectableResource(emailClaims);
    }

    // ── Inscription, providers ──

    @Test
    void register_recordsTheRegistration() {
        fixture.givenCurrentTime(NOW)
                .when(new UserCommand.RegisterUserCommand(USER, EMAIL, SocialProvider.GOOGLE))
                .expectEvents(new UserEvent.UserRegisteredEvent(USER, EMAIL, SocialProvider.GOOGLE, NOW));
    }

    @Test
    void register_withAnEmailAlreadyClaimed_isRejected() {
        claimedEmails.add(EMAIL);
        fixture.givenCurrentTime(NOW)
                .when(new UserCommand.RegisterUserCommand(USER, EMAIL, null))
                .expectNoEvents()
                .expectException(UserProblems.UserAlreadyExistsProblem.class);
    }

    @Test
    void register_theSystemAccount_isBornStaff() {
        fixture.givenCurrentTime(NOW)
                .when(new UserCommand.RegisterUserCommand(SYSTEM, new EmailAddress("system@joutio.dev"), null))
                .expectEvents(
                        new UserEvent.UserRegisteredEvent(SYSTEM, new EmailAddress("system@joutio.dev"), null, NOW),
                        new UserEvent.UserStaffGrantedEvent(SYSTEM, SYSTEM, NOW));
    }

    // ── Rôle d'administrateur ──

    @Test
    void grantStaff_recordsTheRole() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.GrantStaffCommand(USER, ADMIN))
                .expectEvents(new UserEvent.UserStaffGrantedEvent(USER, ADMIN, NOW));
    }

    @Test
    void grantStaff_toAStaffAccount_isANoOp() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), new UserEvent.UserStaffGrantedEvent(USER, ADMIN, NOW))
                .when(new UserCommand.GrantStaffCommand(USER, ADMIN))
                .expectNoEvents();
    }

    @Test
    void grantStaff_toADeletedAccount_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), deleted(USER))
                .when(new UserCommand.GrantStaffCommand(USER, ADMIN))
                .expectException(UserProblems.UserDeletedProblem.class);
    }

    @Test
    void revokeStaff_recordsTheRevocation() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), new UserEvent.UserStaffGrantedEvent(USER, ADMIN, NOW))
                .when(new UserCommand.RevokeStaffCommand(USER, ADMIN))
                .expectEvents(new UserEvent.UserStaffRevokedEvent(USER, ADMIN, NOW));
    }

    @Test
    void revokeStaff_withoutTheRole_isANoOp() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.RevokeStaffCommand(USER, ADMIN))
                .expectNoEvents();
    }

    @Test
    void revokeStaff_fromTheSystemAccount_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(SYSTEM), new UserEvent.UserStaffGrantedEvent(SYSTEM, SYSTEM, NOW))
                .when(new UserCommand.RevokeStaffCommand(SYSTEM, ADMIN))
                .expectException(UserProblems.SystemAccountProtectedProblem.class);
    }

    @Test
    void linkSocialProvider_recordsTheLink() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.LinkSocialProviderCommand(USER, SocialProvider.FACEBOOK))
                .expectEvents(new UserEvent.SocialProviderLinkedEvent(USER, SocialProvider.FACEBOOK, NOW));
    }

    @Test
    void linkSocialProvider_alreadyLinked_isANoOp() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), new UserEvent.SocialProviderLinkedEvent(USER, SocialProvider.GOOGLE, NOW))
                .when(new UserCommand.LinkSocialProviderCommand(USER, SocialProvider.GOOGLE))
                .expectNoEvents();
    }

    @Test
    void linkSocialProvider_onADeletedAccount_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), deleted(USER))
                .when(new UserCommand.LinkSocialProviderCommand(USER, SocialProvider.GOOGLE))
                .expectException(UserProblems.UserDeletedProblem.class);
    }

    // ── Suppression ──

    @Test
    void deleteAccount_recordsTheDeletion() {
        AccountDeletionIdentifier deletionId = new AccountDeletionIdentifier("deletion-1");
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.DeleteAccountCommand(USER, deletionId))
                .expectEvents(new UserEvent.UserAccountDeletedEvent(USER, deletionId, NOW));
    }

    @Test
    void deleteAccount_twice_isANoOp() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), deleted(USER))
                .when(new UserCommand.DeleteAccountCommand(USER, new AccountDeletionIdentifier("deletion-2")))
                .expectNoEvents();
    }

    @Test
    void deleteAccount_ofTheSystemAccount_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(SYSTEM))
                .when(new UserCommand.DeleteAccountCommand(SYSTEM, new AccountDeletionIdentifier("deletion-1")))
                .expectException(UserProblems.SystemAccountProtectedProblem.class);
    }

    // ── Suspension ──

    @Test
    void suspend_recordsTheSuspensionWithTheEmail() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(suspend(HOUR))
                .expectEvents(new UserEvent.UserSuspendedEvent(USER, EMAIL, SUSPENSION, UserSuspensionReason.SPAM,
                        NOTE, ADMIN, NOW, NOW.plusSeconds(3600)));
    }

    @Test
    void suspend_theSystemAccount_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(SYSTEM))
                .when(new UserCommand.SuspendUserCommand(SYSTEM, SUSPENSION, UserSuspensionReason.SPAM, null, ADMIN,
                        ModerationTerm.unlimited()))
                .expectException(UserProblems.SystemAccountProtectedProblem.class);
    }

    @Test
    void suspend_aDeletedAccount_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), deleted(USER))
                .when(suspend(null))
                .expectException(UserProblems.UserDeletedProblem.class);
    }

    @Test
    void suspend_alreadySuspended_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), suspended(null))
                .when(suspend(null))
                .expectException(UserProblems.AlreadySuspendedProblem.class);
    }

    @Test
    void suspend_afterAnExpiredSuspension_isAllowed() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), suspended(NOW.minusSeconds(1)))
                .when(suspend(null))
                .expectEvents(new UserEvent.UserSuspendedEvent(USER, EMAIL, SUSPENSION, UserSuspensionReason.SPAM,
                        NOTE, ADMIN, NOW, null));
    }


    @Test
    void reinstate_recordsTheReinstatementOfTheCurrentSuspension() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), suspended(null))
                .when(new UserCommand.ReinstateUserCommand(USER, SuspensionReinstatementReason.MANUAL, null, ADMIN))
                .expectEvents(new UserEvent.UserReinstatedEvent(USER, EMAIL, SUSPENSION,
                        SuspensionReinstatementReason.MANUAL, null, ADMIN, NOW));
    }

    @Test
    void reinstate_anActiveAccount_isANoOp() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.ReinstateUserCommand(USER, SuspensionReinstatementReason.MANUAL, null, ADMIN))
                .expectNoEvents();
    }

    // ── Premium ──

    @Test
    void grantPremium_recordsTheGrant() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(grant(PREMIUM, HOUR))
                .expectEvents(new UserEvent.UserPremiumGrantedEvent(USER, PREMIUM, PremiumSource.MANUAL,
                        NOW.plusSeconds(3600), ADMIN, NOW));
    }

    @Test
    void grantPremium_sameGrantResent_isANoOp() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), granted(PREMIUM, null))
                .when(grant(PREMIUM, null))
                .expectNoEvents();
    }

    @Test
    void grantPremium_whileAnotherIsActive_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), granted(PREMIUM, null))
                .when(grant(NEXT_PREMIUM, null))
                .expectException(UserProblems.PremiumAlreadyActiveProblem.class);
    }

    @Test
    void grantPremium_afterTheRevocation_startsANewRight() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), granted(PREMIUM, null),
                        new UserEvent.UserPremiumRevokedEvent(USER, PREMIUM, null, ADMIN, NOW.minusSeconds(60)))
                .when(grant(NEXT_PREMIUM, null))
                .expectEvents(new UserEvent.UserPremiumGrantedEvent(USER, NEXT_PREMIUM, PremiumSource.MANUAL, null,
                        ADMIN, NOW));
    }

    @Test
    void grantPremium_afterTheExpiry_startsANewRight() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), granted(PREMIUM, NOW.minusSeconds(1)))
                .when(grant(NEXT_PREMIUM, null))
                .expectSuccessfulHandlerExecution();
    }


    @Test
    void grantPremium_toTheSystemAccount_isRejected() {
        fixture.givenCurrentTime(NOW).andGiven(registered(SYSTEM))
                .when(new UserCommand.GrantPremiumCommand(SYSTEM, PREMIUM, PremiumSource.MANUAL, ModerationTerm.unlimited(), ADMIN))
                .expectException(UserProblems.SystemAccountProtectedProblem.class);
    }

    @Test
    void revokePremium_revokesTheActiveRight() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), granted(PREMIUM, null))
                .when(new UserCommand.RevokePremiumCommand(USER, null, ADMIN))
                .expectEvents(new UserEvent.UserPremiumRevokedEvent(USER, PREMIUM, null, ADMIN, NOW));
    }

    @Test
    void grantPremium_withAnEnd_schedulesItsExpiry() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(grant(PREMIUM, HOUR))
                .expectScheduledDeadlineWithName(NOW.plusSeconds(3600), PremiumRules.EXPIRY_DEADLINE);
    }

    @Test
    void grantPremium_withoutEnd_schedulesNothing() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(grant(PREMIUM, null))
                .expectNoScheduledDeadlines();
    }

    @Test
    void premiumExpiry_atItsEnd_recordsTheExpiry() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .andGivenCommands(grant(PREMIUM, HOUR))
                .whenThenTimeAdvancesTo(NOW.plusSeconds(3600))
                .expectEvents(new UserEvent.UserPremiumExpiredEvent(USER, PREMIUM, NOW.plusSeconds(3600)));
    }

    @Test
    void revokePremium_cancelsTheExpiry() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .andGivenCommands(grant(PREMIUM, HOUR))
                .when(new UserCommand.RevokePremiumCommand(USER, null, ADMIN))
                .expectNoScheduledDeadlines();
    }

    @Test
    void premiumExpiry_afterTheRevocation_recordsNothing() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .andGivenCommands(grant(PREMIUM, HOUR),
                        new UserCommand.RevokePremiumCommand(USER, null, ADMIN))
                .whenThenTimeAdvancesTo(NOW.plusSeconds(3600))
                .expectNoEvents();
    }

    @Test
    void deleteAccount_cancelsTheExpiry() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .andGivenCommands(grant(PREMIUM, HOUR))
                .when(new UserCommand.DeleteAccountCommand(USER, new AccountDeletionIdentifier("deletion-1")))
                .expectNoScheduledDeadlines();
    }

    @Test
    void revokePremium_afterTheExpiry_isANoOp() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), granted(PREMIUM, NOW.minusSeconds(1)),
                        new UserEvent.UserPremiumExpiredEvent(USER, PREMIUM, NOW.minusSeconds(1)))
                .when(new UserCommand.RevokePremiumCommand(USER, null, ADMIN))
                .expectNoEvents();
    }

    @Test
    void revokePremium_expiredGrant_isANoOp() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), granted(PREMIUM, NOW.minusSeconds(1)))
                .when(new UserCommand.RevokePremiumCommand(USER, null, ADMIN))
                .expectNoEvents();
    }

    // ── Date de naissance, CGU ──

    @Test
    void updateBirthDate_fifteenToday_recordsTheDate() {
        LocalDate birthDate = LocalDate.of(2011, 12, 8);
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.UpdateBirthDateCommand(USER, birthDate, USER))
                .expectEvents(new UserEvent.UserBirthDateUpdatedEvent(USER, birthDate, USER, NOW));
    }

    @Test
    void updateBirthDate_fifteenTomorrow_isUnderage() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.UpdateBirthDateCommand(USER, LocalDate.of(2011, 12, 9), USER))
                .expectException(UserProblems.UnderageProblem.class);
    }

    @Test
    void updateBirthDate_inTheFuture_isInvalid() {
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.UpdateBirthDateCommand(USER, LocalDate.of(2027, 1, 1), USER))
                .expectException(UserProblems.InvalidBirthDateProblem.class);
    }

    @Test
    void updateBirthDate_sameDate_isANoOp() {
        LocalDate birthDate = LocalDate.of(2000, 1, 1);
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), new UserEvent.UserBirthDateUpdatedEvent(USER, birthDate, USER, NOW))
                .when(new UserCommand.UpdateBirthDateCommand(USER, birthDate, USER))
                .expectNoEvents();
    }

    @Test
    void acceptTerms_recordsTheVersionOnce() {
        TermsVersion version = new TermsVersion("2026-11");
        fixture.givenCurrentTime(NOW).andGiven(registered(USER))
                .when(new UserCommand.AcceptTermsCommand(USER, version))
                .expectEvents(new UserEvent.UserTermsAcceptedEvent(USER, version, NOW));
        fixture.givenCurrentTime(NOW).andGiven(registered(USER), new UserEvent.UserTermsAcceptedEvent(USER, version, NOW))
                .when(new UserCommand.AcceptTermsCommand(USER, version))
                .expectNoEvents();
    }

    private static UserEvent.UserRegisteredEvent registered(UserIdentifier userId) {
        return new UserEvent.UserRegisteredEvent(userId, EMAIL, null, NOW.minusSeconds(86_400));
    }

    private static UserEvent.UserAccountDeletedEvent deleted(UserIdentifier userId) {
        return new UserEvent.UserAccountDeletedEvent(userId, new AccountDeletionIdentifier("deletion-0"),
                NOW.minusSeconds(60));
    }

    private static UserEvent.UserSuspendedEvent suspended(Instant until) {
        return new UserEvent.UserSuspendedEvent(USER, EMAIL, SUSPENSION, UserSuspensionReason.SPAM, null, ADMIN,
                NOW.minusSeconds(7200), until);
    }

    private static UserCommand.SuspendUserCommand suspend(@Nullable Duration duration) {
        return new UserCommand.SuspendUserCommand(USER, SUSPENSION, UserSuspensionReason.SPAM, NOTE, ADMIN,
                new ModerationTerm(duration));
    }

    private static UserEvent.UserPremiumGrantedEvent granted(UserPremiumIdentifier premiumId, Instant until) {
        return new UserEvent.UserPremiumGrantedEvent(USER, premiumId, PremiumSource.MANUAL, until, ADMIN,
                NOW.minusSeconds(7200));
    }

    private static UserCommand.GrantPremiumCommand grant(UserPremiumIdentifier premiumId, @Nullable Duration duration) {
        return new UserCommand.GrantPremiumCommand(USER, premiumId, PremiumSource.MANUAL, new ModerationTerm(duration),
                ADMIN);
    }
}
