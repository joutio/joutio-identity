package com.joutio.identity.infrastructure.security;

import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.application.port.in.SignInUseCase;
import com.joutio.identity.application.service.SocialUserService;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.query.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FacebookOAuth2UserServiceTest {

    private final SocialUserService socialUserService = mock(SocialUserService.class);
    private final SignInUseCase signIns = mock(SignInUseCase.class);
    private final Roles roles = mock(Roles.class);
    private final FacebookOAuth2UserService service =
            new FacebookOAuth2UserService(socialUserService, signIns, roles);

    @Test
    void rejectsMissingEmailWithoutResolvingUser() {
        DefaultOAuth2User facebookUser = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of("id", "fb-user-1", "name", "Player"),
                "id");

        assertThatThrownBy(() -> service.resolve(facebookUser))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode())
                                .isEqualTo(FacebookOAuth2UserService.EMAIL_MISSING_ERROR_CODE));
        verifyNoInteractions(socialUserService);
    }

    @Test
    void resolvesUserFromFacebookEmail() {
        User user = User.registered(new UserEvent.UserRegisteredEvent(new UserIdentifier("user-1"),
                new EmailAddress("player@example.com"), SocialProvider.FACEBOOK, Instant.now()), 0);
        when(socialUserService.resolveOrCreate(" Player@Example.COM ", SocialProvider.FACEBOOK))
                .thenReturn(user);
        when(roles.forUser(new UserIdentifier("user-1")))
                .thenReturn(List.of(new SimpleGrantedAuthority("ROLE_USER")));

        DefaultOAuth2User facebookUser = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of("id", "fb-user-1", "email", " Player@Example.COM "),
                "id");

        UserPrincipal principal = service.resolve(facebookUser);

        assertThat(principal.getUserId()).isEqualTo("user-1");
        assertThat(principal.getEmail()).isEqualTo("player@example.com");
        assertThat(principal.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_USER");
        verify(socialUserService).resolveOrCreate(" Player@Example.COM ", SocialProvider.FACEBOOK);
    }

    @Test
    void mapsSuspendedAccountToOAuth2Error() {
        User user = User.registered(new UserEvent.UserRegisteredEvent(new UserIdentifier("user-1"),
                new EmailAddress("player@example.com"), SocialProvider.FACEBOOK, Instant.now()), 0);
        when(socialUserService.resolveOrCreate("player@example.com", SocialProvider.FACEBOOK)).thenReturn(user);
        doThrow(new UserProblems.AccountSuspendedProblem(new UserIdentifier("user-1"), null, null))
                .when(signIns).requireAdmissible(new UserIdentifier("user-1"));

        DefaultOAuth2User facebookUser = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of("id", "fb-user-1", "email", "player@example.com"),
                "id");

        assertThatThrownBy(() -> service.resolve(facebookUser))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("account_suspended"));
    }
}
