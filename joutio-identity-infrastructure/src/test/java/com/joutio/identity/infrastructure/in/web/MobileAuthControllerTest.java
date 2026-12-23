package com.joutio.identity.infrastructure.in.web;

import com.joutio.identity.application.port.in.PasswordlessAuthUseCase;
import com.joutio.identity.application.port.in.SignInUseCase;
import com.joutio.identity.application.port.in.SignInUseCase.SignInResult;
import com.joutio.identity.application.service.SocialUserService;
import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.RequiredAction;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.identity.domain.model.SignInOutcome;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.infrastructure.properties.AppProperties;
import com.joutio.identity.infrastructure.security.AuthorizationRevocationService;
import com.joutio.identity.infrastructure.security.FacebookAccessTokenVerifier;
import com.joutio.identity.infrastructure.security.FacebookIdTokenVerifier;
import com.joutio.identity.infrastructure.security.GoogleIdTokenVerifier;
import com.joutio.identity.infrastructure.security.NativeTokenIssuer;
import com.joutio.identity.infrastructure.security.Roles;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MobileAuthControllerTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final EmailAddress EMAIL = new EmailAddress("user@joutio.dev");
    private static final SignInIdentifier SIGN_IN = new SignInIdentifier("sign-in-1");

    private final PasswordlessAuthUseCase passwordless = mock(PasswordlessAuthUseCase.class);
    private final SignInUseCase signIns = mock(SignInUseCase.class);
    private final NativeTokenIssuer tokenIssuer = mock(NativeTokenIssuer.class);
    private final AuthorizationRevocationService revocations = mock(AuthorizationRevocationService.class);
    private final AppProperties properties = mock(AppProperties.class, RETURNS_DEEP_STUBS);
    private final MockMvc mvc;

    MobileAuthControllerTest() {
        when(properties.auth().mobile().clientId()).thenReturn("mobile");
        mvc = MockMvcBuilders.standaloneSetup(new MobileAuthController(passwordless, signIns,
                mock(SocialUserService.class), mock(GoogleIdTokenVerifier.class), mock(FacebookIdTokenVerifier.class),
                mock(FacebookAccessTokenVerifier.class), tokenIssuer, revocations, mock(Roles.class), properties))
                .build();
    }

    @Test
    void aPlayerWithRequiredActions_receivesTheirSignInWithoutTokens() throws Exception {
        when(passwordless.verifyCode("user@joutio.dev", "123456"))
                .thenReturn(new PasswordlessAuthUseCase.AuthenticatedUser(USER, EMAIL));
        when(signIns.start(USER, SignInChannel.MOBILE)).thenReturn(new SignInResult(SignInOutcome.ACTIONS_REQUIRED,
                USER, EMAIL, SIGN_IN, List.of(RequiredAction.BIRTH_DATE, RequiredAction.TERMS),
                new TermsVersion("2026-12")));

        mvc.perform(post("/api/auth/mobile/login-with-code").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@joutio.dev\",\"code\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIONS_REQUIRED"))
                .andExpect(jsonPath("$.signInId").value("sign-in-1"))
                .andExpect(jsonPath("$.actions[0]").value("BIRTH_DATE"))
                .andExpect(jsonPath("$.termsVersion").value("2026-12"))
                .andExpect(jsonPath("$.tokens").doesNotExist());
    }

    @Test
    void theLastAction_returnsTheTokens() throws Exception {
        when(signIns.completeBirthDate(SIGN_IN, SignInChannel.MOBILE, LocalDate.of(2000, 1, 1)))
                .thenReturn(new SignInResult(SignInOutcome.GRANTED, USER, EMAIL, null, List.of(), null));
        when(tokenIssuer.issue(any(), eq("mobile")))
                .thenReturn(new NativeTokenIssuer.IssuedTokens("access", "refresh", "Bearer", 3600));

        mvc.perform(put("/api/auth/mobile/sign-ins/sign-in-1/birth-date").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"birthDate\":\"2000-01-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRANTED"))
                .andExpect(jsonPath("$.tokens.accessToken").value("access"))
                .andExpect(jsonPath("$.tokens.refreshToken").value("refresh"));
    }

    @Test
    void resume_takesTheSessionOverAndSignsThePlayerInAgain() throws Exception {
        when(revocations.takeOver("refresh-1", "mobile")).thenReturn(Optional.of("user-1"));
        when(signIns.start(USER, SignInChannel.MOBILE)).thenReturn(new SignInResult(SignInOutcome.ACTIONS_REQUIRED,
                USER, EMAIL, SIGN_IN, List.of(RequiredAction.TERMS), new TermsVersion("2026-12")));

        mvc.perform(post("/api/auth/mobile/resume").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"refresh-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actions[0]").value("TERMS"));
    }
}
