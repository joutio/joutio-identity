package com.joutio.identity.infrastructure.security;

import com.joutio.identity.application.port.in.SignInUseCase;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.microservice.core.domain.model.security.JoutioPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Fin du login social (Google, Facebook) : retour vers la page qui l'a lancé. Depuis la page des outils
 * ({@link HostedSignIn#SOCIAL_MARKER} en session), on reprend l'autorisation de l'outil. Sinon c'est un joueur, que
 * la connexion ({@link SignInUseCase}) admet (retour dans l'app, session ouverte) ou renvoie à ses actions requises :
 * la session est fermée et l'app reçoit {@code signInId}.
 */
public final class SocialLoginHandlers {

    private static final Logger log = LoggerFactory.getLogger(SocialLoginHandlers.class);

    private SocialLoginHandlers() {
    }

    public static AuthenticationSuccessHandler success(String appSuccessUri, SignInUseCase signIns) {
        return (request, response, authentication) -> {
            if (fromHostedSignIn(request)) {
                response.sendRedirect(HostedSignIn.CONTINUE_PATH);
                return;
            }
            JoutioPrincipal principal = (JoutioPrincipal) authentication.getPrincipal();
            SignInUseCase.SignInResult result =
                    signIns.start(new UserIdentifier(principal.getUserId()), SignInChannel.WEB);
            if (result.granted()) {
                response.sendRedirect(appSuccessUri);
                return;
            }
            new SecurityContextLogoutHandler().logout(request, response, authentication);
            response.sendRedirect(UriComponentsBuilder.fromUriString(appSuccessUri)
                    .replaceQueryParam("signInId", result.signInId())
                    .build()
                    .toUriString());
        };
    }

    public static AuthenticationFailureHandler failure(String appFailureUri) {
        return (request, response, exception) -> {
            String errorCode = "oauth2";
            if (exception instanceof OAuth2AuthenticationException oauth2Exception) {
                String providerError = oauth2Exception.getError().getErrorCode();
                // Code et description de l'erreur OAuth2 (jamais l'identité du joueur) : la seule trace d'un échec.
                log.warn("Social login failed: error={}, description={}", providerError,
                        oauth2Exception.getError().getDescription(), exception);
                if ("account_suspended".equals(providerError)) {
                    errorCode = "account_suspended";
                } else if (FacebookOAuth2UserService.EMAIL_MISSING_ERROR_CODE.equals(providerError)) {
                    errorCode = "facebook_email_missing";
                }
            } else {
                log.warn("Social login failed", exception);
            }
            String base = fromHostedSignIn(request) ? HostedSignIn.PATH : appFailureUri;
            response.sendRedirect(UriComponentsBuilder.fromUriString(base).replaceQueryParam("error", errorCode).build().toUriString());
        };
    }

    /** Consomme la marque posée par {@link HostedSignIn#GOOGLE_PATH}. */
    private static boolean fromHostedSignIn(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(HostedSignIn.SOCIAL_MARKER) == null) {
            return false;
        }
        session.removeAttribute(HostedSignIn.SOCIAL_MARKER);
        return true;
    }
}
