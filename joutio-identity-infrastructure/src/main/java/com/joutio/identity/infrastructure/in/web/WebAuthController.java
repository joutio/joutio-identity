package com.joutio.identity.infrastructure.in.web;

import com.joutio.identity.application.port.in.PasswordlessAuthUseCase;
import com.joutio.identity.application.port.in.SignInUseCase;
import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.microservice.core.domain.model.security.JoutioPrincipal;
import com.joutio.identity.application.service.AccountDeletionCodeService;
import com.joutio.identity.infrastructure.security.AuthorizationRevocationService;
import com.joutio.identity.infrastructure.security.WebSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Authentification de la SPA web.
 *
 * <p>Le web collecte l'OTP dans son propre écran, puis identity connecte le joueur ({@link SignInUseCase}) : admis, il
 * reçoit une session interactive (cookie {@code AUTH_TX}) ; sinon il fait d'abord ses actions requises
 * ({@code /sign-ins/{id}/…}). La suite reste le flux OIDC standard
 * Authorization Code + PKCE ({@code /oauth2/authorize} puis {@code /oauth2/token}).
 * Le login Google web passe par le flux OAuth2 navigateur standard.</p>
 */
@RestController
@RequestMapping("/api/auth/web")
@PrimaryAdapter
public class WebAuthController {

    private static final Logger logger = LoggerFactory.getLogger(WebAuthController.class);

    private final PasswordlessAuthUseCase passwordlessAuthUseCase;
    private final SignInUseCase signIns;
    private final WebSessionService webSessionService;
    private final AuthorizationRevocationService authorizationRevocationService;
    private final AccountDeletionCodeService accountDeletionCodeService;

    public WebAuthController(PasswordlessAuthUseCase passwordlessAuthUseCase,
                             SignInUseCase signIns,
                             WebSessionService webSessionService,
                             AuthorizationRevocationService authorizationRevocationService,
                             AccountDeletionCodeService accountDeletionCodeService) {
        this.passwordlessAuthUseCase = passwordlessAuthUseCase;
        this.signIns = signIns;
        this.webSessionService = webSessionService;
        this.authorizationRevocationService = authorizationRevocationService;
        this.accountDeletionCodeService = accountDeletionCodeService;
    }

    /**
     * Demande l'envoi d'un code de connexion. Répond toujours 202 (anti-énumération).
     */
    @PostMapping("/request-login-code")
    public ResponseEntity<Void> requestLoginCode(@Valid @RequestBody LoginCodeRequest request) {
        passwordlessAuthUseCase.requestCode(request.email());
        return ResponseEntity.accepted().build();
    }

    /**
     * Demande un code de confirmation de suppression de compte. Réponse toujours 202
     * (anti-énumération) ; un code n'est envoyé que pour un compte actif.
     */
    @PostMapping("/request-account-deletion-code")
    public ResponseEntity<Void> requestAccountDeletionCode(
            @Valid @RequestBody LoginCodeRequest request) {
        accountDeletionCodeService.requestCode(request.email());
        return ResponseEntity.accepted().build();
    }

    /**
     * Vérifie le code de suppression sans ouvrir de session. Le BFF enchaîne ensuite la
     * commande de suppression.
     */
    @PostMapping("/verify-account-deletion-code")
    public ResponseEntity<Void> verifyAccountDeletionCode(
            @Valid @RequestBody LoginWithCodeRequest request) {
        accountDeletionCodeService.verifyCode(request.email(), request.code());
        return ResponseEntity.noContent().build();
    }

    /**
     * Vérifie le code, puis connecte le joueur : la session web (cookie {@code AUTH_TX}) s'il est admis, sinon ses
     * actions requises, sans session.
     */
    @PostMapping("/login-with-code")
    public ResponseEntity<WebSignInResponse> loginWithCode(@Valid @RequestBody LoginWithCodeRequest request,
                                                           HttpServletRequest httpRequest,
                                                           HttpServletResponse httpResponse) {
        PasswordlessAuthUseCase.AuthenticatedUser user =
                passwordlessAuthUseCase.verifyCode(request.email(), request.code());
        logger.info("Web sign-in via login code: userId={}", user.userId());
        return respond(signIns.start(user.userId(), SignInChannel.WEB), httpRequest, httpResponse);
    }

    /** Où en est une connexion en cours (après une connexion sociale renvoyée vers l'app avec {@code signInId}). */
    @GetMapping("/sign-ins/{signInId}")
    public ResponseEntity<WebSignInResponse> signIn(@PathVariable String signInId,
                                                    HttpServletRequest httpRequest,
                                                    HttpServletResponse httpResponse) {
        return respond(signIns.pending(new SignInIdentifier(signInId), SignInChannel.WEB), httpRequest, httpResponse);
    }

    /** La date de naissance d'une connexion en cours ; la dernière action ouvre la session. */
    @PutMapping("/sign-ins/{signInId}/birth-date")
    public ResponseEntity<WebSignInResponse> birthDate(@PathVariable String signInId,
                                                       @Valid @RequestBody BirthDateRequest request,
                                                       HttpServletRequest httpRequest,
                                                       HttpServletResponse httpResponse) {
        return respond(signIns.completeBirthDate(
                new SignInIdentifier(signInId), SignInChannel.WEB, request.birthDate()), httpRequest, httpResponse);
    }

    /** Les CGU acceptées par une connexion en cours ; la dernière action ouvre la session. */
    @PutMapping("/sign-ins/{signInId}/terms")
    public ResponseEntity<WebSignInResponse> terms(@PathVariable String signInId,
                                                   @Valid @RequestBody TermsRequest request,
                                                   HttpServletRequest httpRequest,
                                                   HttpServletResponse httpResponse) {
        return respond(signIns.acceptTerms(new SignInIdentifier(signInId), SignInChannel.WEB,
                new TermsVersion(request.version())), httpRequest, httpResponse);
    }

    /**
     * Reprend la connexion de la session web quand l'autorisation est refusée en {@code interaction_required} (CGU
     * changées) : ses actions requises, puis une session renouvelée.
     */
    @PostMapping("/resume")
    public ResponseEntity<WebSignInResponse> resume(@AuthenticationPrincipal JoutioPrincipal principal,
                                                    HttpServletRequest httpRequest,
                                                    HttpServletResponse httpResponse) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        logger.info("Web session resumed: userId={}", principal.getUserId());
        return respond(signIns.start(new UserIdentifier(principal.getUserId()), SignInChannel.WEB),
                httpRequest, httpResponse);
    }

    /**
     * Démarre le login Google web : redirige vers le flux OAuth2 navigateur standard.
     * Le wrapper garde la surface d'authentification lisible côté client.
     */
    @GetMapping("/start-google-login")
    public ResponseEntity<Void> startGoogleLogin() {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create("/oauth2/authorization/google"))
                .build();
    }

    /**
     * Démarre le login Facebook web : redirige vers le flux OAuth2 navigateur standard.
     */
    @GetMapping("/start-facebook-login")
    public ResponseEntity<Void> startFacebookLogin() {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create("/oauth2/authorization/facebook"))
                .build();
    }

    /**
     * Ferme la session web et révoque l'autorisation OAuth2 si un refresh token est fourni.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody(required = false) LogoutRequest request,
                                       HttpServletRequest httpRequest) {
        if (request != null && StringUtils.hasText(request.refreshToken())) {
            authorizationRevocationService.revoke(request.refreshToken());
        }
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

    /** La connexion accordée ouvre la session web ; en attente, aucune session. */
    private ResponseEntity<WebSignInResponse> respond(SignInUseCase.SignInResult result,
                                                      HttpServletRequest httpRequest,
                                                      HttpServletResponse httpResponse) {
        if (result.granted()) {
            webSessionService.establishSession(result.userId(), result.email(), httpRequest, httpResponse);
        }
        String signInId = result.signInId() == null ? null : result.signInId().value();
        String termsVersion = result.termsVersion() == null ? null : result.termsVersion().value();
        return ResponseEntity.ok(new WebSignInResponse(result.outcome(), result.userId().value(),
                result.email().value(), signInId, result.actions(), termsVersion));
    }
}
