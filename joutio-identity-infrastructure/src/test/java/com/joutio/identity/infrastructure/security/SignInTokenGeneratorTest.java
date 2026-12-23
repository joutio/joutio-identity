package com.joutio.identity.infrastructure.security;

import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserSuspension;
import com.joutio.microservice.core.domain.model.security.JoutioPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SignInTokenGeneratorTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");

    private final OAuth2TokenGenerator<OAuth2Token> delegate = mock(OAuth2TokenGenerator.class);
    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final OAuth2TokenContext context = mock(OAuth2TokenContext.class);
    private final Authentication authentication = mock(Authentication.class);
    private final JoutioPrincipal principal = mock(JoutioPrincipal.class);
    private final RegisteredClient player = client("mobile");
    private final RegisteredClient tool = client("console");
    private final SignInTokenGenerator generator = new SignInTokenGenerator(delegate, users,
            new AccountPolicy(null, new TermsVersion("2026-12")), Set.of("console"), Clock.systemUTC());

    @Test
    void suspendedPrincipal_cannotObtainToken() {
        when(context.getPrincipal()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(principal.getUserId()).thenReturn("user-1");
        when(context.getRegisteredClient()).thenReturn(player);
        when(users.findById(USER)).thenReturn(Optional.of(suspended("s1")));

        assertThatThrownBy(() -> generator.generate(context))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getDescription()).isEqualTo("account_suspended"));
    }

    @Test
    void playerWithPendingActions_isAskedToInteract() {
        when(context.getPrincipal()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(principal.getUserId()).thenReturn("user-1");
        when(context.getRegisteredClient()).thenReturn(player);
        when(users.findById(USER)).thenReturn(Optional.of(active()));

        assertThatThrownBy(() -> generator.generate(context))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("interaction_required"));
    }

    @Test
    void toolClient_ignoresPlayerActions() {
        when(context.getPrincipal()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(principal.getUserId()).thenReturn("user-1");
        when(context.getRegisteredClient()).thenReturn(tool);
        when(users.findById(USER)).thenReturn(Optional.of(active()));
        OAuth2Token token = mock(OAuth2Token.class);
        when(delegate.generate(any())).thenReturn(token);

        assertThat(generator.generate(context)).isSameAs(token);
    }

    @Test
    void admittedPlayer_delegates() {
        when(context.getPrincipal()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(principal.getUserId()).thenReturn("user-1");
        when(context.getRegisteredClient()).thenReturn(player);
        when(users.findById(USER)).thenReturn(Optional.of(
                active().toBuilder().termsVersion(new TermsVersion("2026-12")).build()));
        OAuth2Token token = mock(OAuth2Token.class);
        when(delegate.generate(any())).thenReturn(token);

        assertThat(generator.generate(context)).isSameAs(token);
    }

    @Test
    void clientCredentialsPrincipal_skipsUserCheck() {
        when(context.getPrincipal()).thenReturn(null);
        OAuth2Token token = mock(OAuth2Token.class);
        when(delegate.generate(any())).thenReturn(token);

        assertThat(generator.generate(context)).isSameAs(token);
    }

    private static User suspended(String suspensionId) {
        Instant now = Instant.now();
        UserSuspension suspension = new UserSuspension(new UserSuspensionIdentifier(suspensionId),
                UserSuspensionReason.SPAM, null, new UserIdentifier("admin-1"), now, now.plusSeconds(3600),
                null, null, null, null);
        return active().toBuilder().status(AccountStatus.SUSPENDED).suspensions(List.of(suspension)).build();
    }

    private static RegisteredClient client(String clientId) {
        return RegisteredClient.withId(clientId + "-id")
                .clientId(clientId)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .build();
    }

    private static User active() {
        return User.registered(new UserEvent.UserRegisteredEvent(USER, new EmailAddress("user@joutio.dev"), null, Instant.now()), 0);
    }
}
