package com.joutio.identity.domain.aggregate;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

class UserAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final UserIdentifier ADMIN = new UserIdentifier("admin-1");
    private static final UserIdentifier SYSTEM = new UserIdentifier(JoutioConstants.SYSTEM_USER_ID);
    private static final UserSuspensionIdentifier SUSPENSION = new UserSuspensionIdentifier("suspension-1");
    private static final UserPremiumIdentifier PREMIUM = new UserPremiumIdentifier("premium-1");
    private static final UserPremiumIdentifier NEXT_PREMIUM = new UserPremiumIdentifier("premium-2");
    private static final String EMAIL = "user@joutio.dev";

    private final AggregateTestFixture<UserAggregate> fixture = new AggregateTestFixture<>(UserAggregate.class);

    // ── Inscription, providers ──

    @Test
    void register_recordsTheRegistration() {
        fixture.givenNoPriorActivity()
                .when(new UserCommand.RegisterUserCommand(USER, EMAIL, SocialProvider.GOOGLE, NOW))
                .expectEvents(new UserEvent.UserRegisteredEvent(USER, EMAIL, SocialProvider.GOOGLE, NOW));
    }

    @Test
    void register_withAnInvalidEmail_isRejected() {
        fixture.givenNoPriorActivity()
                .when(new UserCommand.RegisterUserCommand(USER, "not-an-email", null, NOW))
                .expectException(UserProblems.InvalidEmailFormatProblem.class);
    }

    @Test
    void linkSocialProvider_recordsTheLink() {
        fixture.given(registered(USER))
                .when(new UserCommand.LinkSocialProviderCommand(USER, SocialProvider.FACEBOOK, NOW))
                .expectEvents(new UserEvent.SocialProviderLinkedEvent(USER, SocialProvider.FACEBOOK, NOW));
    }

    @Test
    void linkSocialProvider_alreadyLinked_isANoOp() {
        fixture.given(registered(USER), new UserEvent.SocialProviderLinkedEvent(USER, SocialProvider.GOOGLE, NOW))
                .when(new UserCommand.LinkSocialProviderCommand(USER, SocialProvider.GOOGLE, NOW))
                .expectNoEvents();
    }

    @Test
    void linkSocialProvider_onADeletedAccount_isRejected() {
        fixture.given(registered(USER), deleted(USER))
                .when(new UserCommand.LinkSocialProviderCommand(USER, SocialProvider.GOOGLE, NOW))
                .expectException(UserProblems.UserDeletedProblem.class);
    }

    // ── Suppression ──

    @Test
    void deleteAccount_recordsTheDeletion() {
        AccountDeletionIdentifier deletionId = new AccountDeletionIdentifier("deletion-1");
        fixture.given(registered(USER))
                .when(new UserCommand.DeleteAccountCommand(USER, deletionId, NOW))
                .expectEvents(new UserEvent.UserAccountDeletedEvent(USER, deletionId, NOW));
    }

    @Test
    void deleteAccount_twice_isANoOp() {
        fixture.given(registered(USER), deleted(USER))
                .when(new UserCommand.DeleteAccountCommand(USER, new AccountDeletionIdentifier("deletion-2"), NOW))
                .expectNoEvents();
    }

    @Test
    void deleteAccount_ofTheSystemAccount_isRejected() {
        fixture.given(registered(SYSTEM))
                .when(new UserCommand.DeleteAccountCommand(SYSTEM, new AccountDeletionIdentifier("deletion-1"), NOW))
                .expectException(UserProblems.SystemAccountProtectedProblem.class);
    }

    // ── Suspension ──

    @Test
    void suspend_recordsTheSuspensionWithTheEmail() {
        fixture.given(registered(USER))
                .when(suspend(NOW.plusSeconds(3600)))
                .expectEvents(new UserEvent.UserSuspendedEvent(USER, EMAIL, SUSPENSION, UserSuspensionReason.SPAM,
                        "note", ADMIN, NOW, NOW.plusSeconds(3600)));
    }

    @Test
    void suspend_theSystemAccount_isRejected() {
        fixture.given(registered(SYSTEM))
                .when(new UserCommand.SuspendUserCommand(SYSTEM, SUSPENSION, UserSuspensionReason.SPAM, null, ADMIN,
                        null, NOW))
                .expectException(UserProblems.SystemAccountProtectedProblem.class);
    }

    @Test
    void suspend_aDeletedAccount_isRejected() {
        fixture.given(registered(USER), deleted(USER))
                .when(suspend(null))
                .expectException(UserProblems.UserDeletedProblem.class);
    }

    @Test
    void suspend_alreadySuspended_isRejected() {
        fixture.given(registered(USER), suspended(null))
                .when(suspend(null))
                .expectException(UserProblems.AlreadySuspendedProblem.class);
    }

    @Test
    void suspend_afterAnExpiredSuspension_isAllowed() {
        fixture.given(registered(USER), suspended(NOW.minusSeconds(1)))
                .when(suspend(null))
                .expectEvents(new UserEvent.UserSuspendedEvent(USER, EMAIL, SUSPENSION, UserSuspensionReason.SPAM,
                        "note", ADMIN, NOW, null));
    }

    @Test
    void suspend_withAnEndBeforeItsStart_isRejected() {
        fixture.given(registered(USER))
                .when(suspend(NOW.minusSeconds(1)))
                .expectException(UserProblems.InvalidSuspensionProblem.class);
    }

    @Test
    void reinstate_recordsTheReinstatementOfTheCurrentSuspension() {
        fixture.given(registered(USER), suspended(null))
                .when(new UserCommand.ReinstateUserCommand(USER, SuspensionReinstatementReason.MANUAL, null, ADMIN,
                        NOW))
                .expectEvents(new UserEvent.UserReinstatedEvent(USER, EMAIL, SUSPENSION,
                        SuspensionReinstatementReason.MANUAL, null, ADMIN, NOW));
    }

    @Test
    void reinstate_anActiveAccount_isANoOp() {
        fixture.given(registered(USER))
                .when(new UserCommand.ReinstateUserCommand(USER, SuspensionReinstatementReason.MANUAL, null, ADMIN,
                        NOW))
                .expectNoEvents();
    }

    // ── Premium ──

    @Test
    void grantPremium_recordsTheGrant() {
        fixture.given(registered(USER))
                .when(grant(PREMIUM, NOW.plusSeconds(3600)))
                .expectEvents(new UserEvent.UserPremiumGrantedEvent(USER, PREMIUM, PremiumSource.MANUAL,
                        NOW.plusSeconds(3600), ADMIN, NOW));
    }

    @Test
    void grantPremium_sameGrantResent_isANoOp() {
        fixture.given(registered(USER), granted(PREMIUM, null))
                .when(grant(PREMIUM, null))
                .expectNoEvents();
    }

    @Test
    void grantPremium_whileAnotherIsActive_isRejected() {
        fixture.given(registered(USER), granted(PREMIUM, null))
                .when(grant(NEXT_PREMIUM, null))
                .expectException(UserProblems.PremiumAlreadyActiveProblem.class);
    }

    @Test
    void grantPremium_afterTheRevocation_startsANewRight() {
        fixture.given(registered(USER), granted(PREMIUM, null),
                        new UserEvent.UserPremiumRevokedEvent(USER, PREMIUM, null, ADMIN, NOW.minusSeconds(60)))
                .when(grant(NEXT_PREMIUM, null))
                .expectEvents(new UserEvent.UserPremiumGrantedEvent(USER, NEXT_PREMIUM, PremiumSource.MANUAL, null,
                        ADMIN, NOW));
    }

    @Test
    void grantPremium_afterTheExpiry_startsANewRight() {
        fixture.given(registered(USER), granted(PREMIUM, NOW.minusSeconds(1)))
                .when(grant(NEXT_PREMIUM, null))
                .expectSuccessfulHandlerExecution();
    }

    @Test
    void grantPremium_withAPastEnd_isRejected() {
        fixture.given(registered(USER))
                .when(grant(PREMIUM, NOW.minusSeconds(1)))
                .expectException(UserProblems.InvalidPremiumGrantProblem.class);
    }

    @Test
    void grantPremium_toTheSystemAccount_isRejected() {
        fixture.given(registered(SYSTEM))
                .when(new UserCommand.GrantPremiumCommand(SYSTEM, PREMIUM, PremiumSource.MANUAL, null, ADMIN, NOW))
                .expectException(UserProblems.SystemAccountProtectedProblem.class);
    }

    @Test
    void revokePremium_revokesTheActiveRight() {
        fixture.given(registered(USER), granted(PREMIUM, null))
                .when(new UserCommand.RevokePremiumCommand(USER, null, ADMIN, NOW))
                .expectEvents(new UserEvent.UserPremiumRevokedEvent(USER, PREMIUM, null, ADMIN, NOW));
    }

    @Test
    void revokePremium_expiredGrant_isANoOp() {
        fixture.given(registered(USER), granted(PREMIUM, NOW.minusSeconds(1)))
                .when(new UserCommand.RevokePremiumCommand(USER, null, ADMIN, NOW))
                .expectNoEvents();
    }

    // ── Date de naissance, CGU ──

    @Test
    void updateBirthDate_fifteenToday_recordsTheDate() {
        LocalDate birthDate = LocalDate.of(2011, 12, 8);
        fixture.given(registered(USER))
                .when(new UserCommand.UpdateBirthDateCommand(USER, birthDate, USER, NOW))
                .expectEvents(new UserEvent.UserBirthDateUpdatedEvent(USER, birthDate, USER, NOW));
    }

    @Test
    void updateBirthDate_fifteenTomorrow_isUnderage() {
        fixture.given(registered(USER))
                .when(new UserCommand.UpdateBirthDateCommand(USER, LocalDate.of(2011, 12, 9), USER, NOW))
                .expectException(UserProblems.UnderageProblem.class);
    }

    @Test
    void updateBirthDate_inTheFuture_isInvalid() {
        fixture.given(registered(USER))
                .when(new UserCommand.UpdateBirthDateCommand(USER, LocalDate.of(2027, 1, 1), USER, NOW))
                .expectException(UserProblems.InvalidBirthDateProblem.class);
    }

    @Test
    void updateBirthDate_sameDate_isANoOp() {
        LocalDate birthDate = LocalDate.of(2000, 1, 1);
        fixture.given(registered(USER), new UserEvent.UserBirthDateUpdatedEvent(USER, birthDate, USER, NOW))
                .when(new UserCommand.UpdateBirthDateCommand(USER, birthDate, USER, NOW))
                .expectNoEvents();
    }

    @Test
    void acceptTerms_recordsTheTrimmedVersionOnce() {
        fixture.given(registered(USER))
                .when(new UserCommand.AcceptTermsCommand(USER, " 2026-11 ", NOW))
                .expectEvents(new UserEvent.UserTermsAcceptedEvent(USER, "2026-11", NOW));
        fixture.given(registered(USER), new UserEvent.UserTermsAcceptedEvent(USER, "2026-11", NOW))
                .when(new UserCommand.AcceptTermsCommand(USER, "2026-11", NOW))
                .expectNoEvents();
    }

    @Test
    void acceptTerms_blankVersion_isRejected() {
        fixture.given(registered(USER))
                .when(new UserCommand.AcceptTermsCommand(USER, " ", NOW))
                .expectException(UserProblems.InvalidTermsVersionProblem.class);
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

    private static UserCommand.SuspendUserCommand suspend(Instant until) {
        return new UserCommand.SuspendUserCommand(USER, SUSPENSION, UserSuspensionReason.SPAM, "note", ADMIN, until,
                NOW);
    }

    private static UserEvent.UserPremiumGrantedEvent granted(UserPremiumIdentifier premiumId, Instant until) {
        return new UserEvent.UserPremiumGrantedEvent(USER, premiumId, PremiumSource.MANUAL, until, ADMIN,
                NOW.minusSeconds(7200));
    }

    private static UserCommand.GrantPremiumCommand grant(UserPremiumIdentifier premiumId, Instant until) {
        return new UserCommand.GrantPremiumCommand(USER, premiumId, PremiumSource.MANUAL, until, ADMIN, NOW);
    }
}
