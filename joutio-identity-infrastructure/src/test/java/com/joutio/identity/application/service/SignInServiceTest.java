package com.joutio.identity.application.service;

import com.joutio.identity.application.port.in.SignInUseCase.SignInResult;
import com.joutio.identity.application.port.out.SignInRepositoryPort;
import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.RequiredAction;
import com.joutio.identity.domain.model.SignIn;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.identity.domain.model.SignInOutcome;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserSuspension;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SignInServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final EmailAddress EMAIL = new EmailAddress("user@joutio.dev");
    private static final TermsVersion TERMS = new TermsVersion("2026-12");
    private static final SignInIdentifier SIGN_IN = new SignInIdentifier("sign-in-1");

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final SignInRepositoryPort signIns = mock(SignInRepositoryPort.class);
    private final ProjectedUserCommands accounts = mock(ProjectedUserCommands.class);
    private final SignInService service = new SignInService(users, signIns,
            new AccountPolicy(NOW.minusSeconds(86_400), TERMS), accounts,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void anAdmittedPlayer_isGrantedWithoutPendingSignIn() {
        when(users.findById(USER)).thenReturn(Optional.of(registered(NOW.minusSeconds(172_800)).toBuilder()
                .termsVersion(TERMS).build()));

        SignInResult result = service.start(USER, SignInChannel.MOBILE);

        assertThat(result.outcome()).isEqualTo(SignInOutcome.GRANTED);
        verify(signIns, never()).save(any());
    }

    @Test
    void aNewPlayer_waitsForTheirActionsInOrder() {
        when(users.findById(USER)).thenReturn(Optional.of(registered(NOW)));

        SignInResult result = service.start(USER, SignInChannel.MOBILE);

        assertThat(result.outcome()).isEqualTo(SignInOutcome.ACTIONS_REQUIRED);
        assertThat(result.actions()).containsExactly(RequiredAction.BIRTH_DATE, RequiredAction.TERMS);
        assertThat(result.termsVersion()).isEqualTo(TERMS);
        ArgumentCaptor<SignIn> saved = ArgumentCaptor.forClass(SignIn.class);
        verify(signIns).save(saved.capture());
        assertThat(saved.getValue().signInId()).isEqualTo(result.signInId());
        verify(signIns).deleteExpiredBefore(NOW);
    }

    @Test
    void aSuspendedPlayer_isRefused() {
        UserSuspension suspension = new UserSuspension(new UserSuspensionIdentifier("s-1"), UserSuspensionReason.SPAM,
                null, new UserIdentifier("admin-1"), NOW, NOW.plusSeconds(3600), null, null, null, null);
        when(users.findById(USER)).thenReturn(Optional.of(registered(NOW).toBuilder()
                .status(AccountStatus.SUSPENDED).suspensions(List.of(suspension)).build()));

        assertThatThrownBy(() -> service.start(USER, SignInChannel.WEB))
                .isInstanceOf(UserProblems.AccountSuspendedProblem.class);
    }

    @Test
    void theBirthDate_isACommandOfTheAccount_thenTheNextActionRemains() {
        LocalDate birthDate = LocalDate.of(2000, 1, 1);
        when(signIns.findById(SIGN_IN)).thenReturn(Optional.of(pending(SignInChannel.MOBILE,
                RequiredAction.BIRTH_DATE, RequiredAction.TERMS)));
        when(users.findById(USER)).thenReturn(Optional.of(registered(NOW)));

        SignInResult result = service.completeBirthDate(SIGN_IN, SignInChannel.MOBILE, birthDate);

        verify(accounts).send(eq(new UserCommand.UpdateBirthDateCommand(USER, birthDate, USER)), any());
        assertThat(result.actions()).containsExactly(RequiredAction.TERMS);
        verify(signIns).save(any());
    }

    @Test
    void theLastAction_completesTheSignIn() {
        when(signIns.findById(SIGN_IN)).thenReturn(Optional.of(pending(SignInChannel.WEB, RequiredAction.TERMS)));
        when(users.findById(USER)).thenReturn(Optional.of(registered(NOW)));

        SignInResult result = service.acceptTerms(SIGN_IN, SignInChannel.WEB, TERMS);

        verify(accounts).send(eq(new UserCommand.AcceptTermsCommand(USER, TERMS)), any());
        assertThat(result.outcome()).isEqualTo(SignInOutcome.GRANTED);
        verify(signIns).deleteById(SIGN_IN);
    }

    @Test
    void outdatedTerms_areRefused() {
        when(signIns.findById(SIGN_IN)).thenReturn(Optional.of(pending(SignInChannel.WEB, RequiredAction.TERMS)));

        assertThatThrownBy(() -> service.acceptTerms(SIGN_IN, SignInChannel.WEB, new TermsVersion("2026-06")))
                .isInstanceOf(UserProblems.TermsVersionOutdatedProblem.class);
        verify(accounts, never()).send(any(), any());
    }

    @Test
    void aSignInOfAnotherClient_isNotFound() {
        when(signIns.findById(SIGN_IN)).thenReturn(Optional.of(pending(SignInChannel.WEB, RequiredAction.TERMS)));

        assertThatThrownBy(() -> service.pending(SIGN_IN, SignInChannel.MOBILE))
                .isInstanceOf(UserProblems.SignInNotFoundProblem.class);
    }

    @Test
    void anExpiredSignIn_isNotFound() {
        when(signIns.findById(SIGN_IN)).thenReturn(Optional.of(new SignIn(SIGN_IN, USER, SignInChannel.WEB,
                List.of(RequiredAction.TERMS), NOW)));

        assertThatThrownBy(() -> service.pending(SIGN_IN, SignInChannel.WEB))
                .isInstanceOf(UserProblems.SignInNotFoundProblem.class);
    }

    private static SignIn pending(SignInChannel channel, RequiredAction... actions) {
        return SignIn.start(SIGN_IN, USER, channel, List.of(actions), NOW);
    }

    private static User registered(Instant createdAt) {
        return User.registered(new UserEvent.UserRegisteredEvent(USER, EMAIL, null, createdAt), 0);
    }
}
