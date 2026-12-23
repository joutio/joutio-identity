package com.joutio.identity.infrastructure.security;

import com.joutio.identity.application.port.in.SignInUseCase;
import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.RequiredAction;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.identity.domain.model.SignInOutcome;
import com.joutio.identity.domain.model.TermsVersion;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SocialLoginHandlersTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final EmailAddress EMAIL = new EmailAddress("user@joutio.dev");

    private final SignInUseCase signIns = mock(SignInUseCase.class);

    @Test
    void anAdmittedPlayerReturnsToTheApp() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(signIns.start(USER, SignInChannel.WEB)).thenReturn(new SignInUseCase.SignInResult(
                SignInOutcome.GRANTED, USER, EMAIL, null, List.of(), null));
        SocialLoginHandlers.success("https://app/login?social=success", signIns)
                .onAuthenticationSuccess(request, response, player());
        assertThat(response.getRedirectedUrl()).isEqualTo("https://app/login?social=success");
    }

    @Test
    void aPlayerWithRequiredActionsLeavesWithoutSessionAndTheirSignIn() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(signIns.start(USER, SignInChannel.WEB)).thenReturn(new SignInUseCase.SignInResult(
                SignInOutcome.ACTIONS_REQUIRED, USER, EMAIL, new SignInIdentifier("sign-in-1"),
                List.of(RequiredAction.TERMS), new TermsVersion("2026-12")));
        SocialLoginHandlers.success("https://app/login?social=success", signIns)
                .onAuthenticationSuccess(request, response, player());
        assertThat(response.getRedirectedUrl()).isEqualTo("https://app/login?social=success&signInId=sign-in-1");
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void successFromTheToolsPageResumesTheAuthorizationOnce() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(HostedSignIn.SOCIAL_MARKER, Boolean.TRUE);
        MockHttpServletResponse response = new MockHttpServletResponse();
        SocialLoginHandlers.success("https://app/login?social=success", signIns)
                .onAuthenticationSuccess(request, response, new TestingAuthenticationToken("u", null));
        assertThat(response.getRedirectedUrl()).isEqualTo("/sign-in/continue");
        assertThat(request.getSession().getAttribute(HostedSignIn.SOCIAL_MARKER)).isNull();
    }

    private static TestingAuthenticationToken player() {
        return new TestingAuthenticationToken(new UserPrincipal(USER.value(), EMAIL.value(), List.of()), null);
    }

    @Test
    void failureFromTheToolsPageStaysOnIt() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(HostedSignIn.SOCIAL_MARKER, Boolean.TRUE);
        MockHttpServletResponse response = new MockHttpServletResponse();
        SocialLoginHandlers.failure("https://app/login?error")
                .onAuthenticationFailure(request, response, new OAuth2AuthenticationException(new OAuth2Error("account_suspended")));
        assertThat(response.getRedirectedUrl()).isEqualTo("/sign-in?error=account_suspended");
    }

    @Test
    void failureReturnsToTheAppByDefault() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        SocialLoginHandlers.failure("https://app/login?error")
                .onAuthenticationFailure(request, response, new OAuth2AuthenticationException(new OAuth2Error("x")));
        assertThat(response.getRedirectedUrl()).isEqualTo("https://app/login?error=oauth2");
    }
}
