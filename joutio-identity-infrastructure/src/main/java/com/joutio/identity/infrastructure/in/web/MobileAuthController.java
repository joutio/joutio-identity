package com.joutio.identity.infrastructure.in.web;

import com.joutio.identity.application.port.in.PasswordlessAuthUseCase;
import com.joutio.identity.application.port.in.SignInUseCase;
import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.application.service.SocialUserService;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.infrastructure.properties.AppProperties;
import com.joutio.identity.infrastructure.security.AuthorizationRevocationService;
import com.joutio.identity.infrastructure.security.FacebookAccessTokenVerifier;
import com.joutio.identity.infrastructure.security.FacebookIdTokenVerifier;
import com.joutio.identity.infrastructure.security.FacebookIdentity;
import com.joutio.identity.infrastructure.security.GoogleIdTokenVerifier;
import com.joutio.identity.infrastructure.security.NativeTokenIssuer;
import com.joutio.identity.infrastructure.security.Roles;
import com.joutio.identity.infrastructure.security.UserPrincipal;
import jakarta.validation.Valid;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexion native mobile : OTP email, Google ou Facebook, puis la connexion du joueur ({@link SignInUseCase}).
 *
 * <p>Une connexion accordée rend directement les jetons OAuth2 (access JWT + refresh) : pas de navigateur, pas de
 * cookie. Sinon le joueur fait ses actions requises ({@code /sign-ins/{id}/…}) et la dernière rend les jetons. Le
 * refresh utilise ensuite le endpoint standard {@code /oauth2/token} ; refusé en {@code interaction_required}, il se
 * reprend par {@code /resume}.</p>
 */
@RestController
@RequestMapping("/api/auth/mobile")
@PrimaryAdapter
public class MobileAuthController {

    private static final Logger logger = LoggerFactory.getLogger(MobileAuthController.class);

    private final PasswordlessAuthUseCase passwordlessAuthUseCase;
    private final SignInUseCase signIns;
    private final SocialUserService socialUserService;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final FacebookIdTokenVerifier facebookIdTokenVerifier;
    private final FacebookAccessTokenVerifier facebookAccessTokenVerifier;
    private final NativeTokenIssuer nativeTokenIssuer;
    private final AuthorizationRevocationService authorizationRevocationService;
    private final Roles roles;
    private final AppProperties properties;

    public MobileAuthController(PasswordlessAuthUseCase passwordlessAuthUseCase,
                                SignInUseCase signIns,
                                SocialUserService socialUserService,
                                GoogleIdTokenVerifier googleIdTokenVerifier,
                                FacebookIdTokenVerifier facebookIdTokenVerifier,
                                FacebookAccessTokenVerifier facebookAccessTokenVerifier,
                                NativeTokenIssuer nativeTokenIssuer,
                                AuthorizationRevocationService authorizationRevocationService,
                                Roles roles,
                                AppProperties properties) {
        this.passwordlessAuthUseCase = passwordlessAuthUseCase;
        this.signIns = signIns;
        this.socialUserService = socialUserService;
        this.googleIdTokenVerifier = googleIdTokenVerifier;
        this.facebookIdTokenVerifier = facebookIdTokenVerifier;
        this.facebookAccessTokenVerifier = facebookAccessTokenVerifier;
        this.nativeTokenIssuer = nativeTokenIssuer;
        this.authorizationRevocationService = authorizationRevocationService;
        this.roles = roles;
        this.properties = properties;
    }

    /**
     * Demande l'envoi d'un code de connexion. Répond toujours 202 (anti-énumération).
     */
    @PostMapping("/request-login-code")
    public ResponseEntity<Void> requestLoginCode(@Valid @RequestBody LoginCodeRequest request) {
        passwordlessAuthUseCase.requestCode(request.email());
        return ResponseEntity.accepted().build();
    }

    /** Vérifie le code OTP, puis connecte le joueur : ses jetons, ou ses actions requises. */
    @PostMapping("/login-with-code")
    public ResponseEntity<MobileSignInResponse> loginWithCode(@Valid @RequestBody LoginWithCodeRequest request) {
        PasswordlessAuthUseCase.AuthenticatedUser user =
                passwordlessAuthUseCase.verifyCode(request.email(), request.code());
        logger.info("Mobile sign-in via login code: userId={}", user.userId());
        return respond(signIns.start(user.userId(), SignInChannel.MOBILE));
    }

    /** Vérifie l'ID token Google du SDK natif, puis connecte le joueur. */
    @PostMapping("/login-with-google")
    public ResponseEntity<MobileSignInResponse> loginWithGoogle(@Valid @RequestBody LoginWithGoogleRequest request) {
        GoogleIdTokenVerifier.GoogleIdentity identity = googleIdTokenVerifier.verify(request.idToken());
        User user = socialUserService.resolveOrCreate(identity.email(), SocialProvider.GOOGLE);
        logger.info("Mobile sign-in via Google: userId={}", user.userId());
        return respond(signIns.start(user.userId(), SignInChannel.MOBILE));
    }

    /**
     * Vérifie l'identité Facebook native, puis connecte le joueur.
     *
     * <p>iOS (Limited Login) fournit un ID token OIDC + nonce ; Android (login
     * classique) fournit un access token vérifié auprès de Graph.</p>
     */
    @PostMapping("/login-with-facebook")
    public ResponseEntity<MobileSignInResponse> loginWithFacebook(
            @Valid @RequestBody LoginWithFacebookRequest request) {
        FacebookIdentity identity = StringUtils.hasText(request.idToken())
                ? facebookIdTokenVerifier.verify(request.idToken(), request.nonce())
                : facebookAccessTokenVerifier.verify(request.accessToken());
        User user = socialUserService.resolveOrCreate(identity.email(), SocialProvider.FACEBOOK);
        logger.info("Mobile sign-in via Facebook: userId={}", user.userId());
        return respond(signIns.start(user.userId(), SignInChannel.MOBILE));
    }

    /** Où en est une connexion en cours. */
    @GetMapping("/sign-ins/{signInId}")
    public ResponseEntity<MobileSignInResponse> signIn(@PathVariable String signInId) {
        return respond(signIns.pending(new SignInIdentifier(signInId), SignInChannel.MOBILE));
    }

    /** La date de naissance d'une connexion en cours ; la dernière action rend les jetons. */
    @PutMapping("/sign-ins/{signInId}/birth-date")
    public ResponseEntity<MobileSignInResponse> birthDate(@PathVariable String signInId,
                                                          @Valid @RequestBody BirthDateRequest request) {
        return respond(signIns.completeBirthDate(
                new SignInIdentifier(signInId), SignInChannel.MOBILE, request.birthDate()));
    }

    /** Les CGU acceptées par une connexion en cours ; la dernière action rend les jetons. */
    @PutMapping("/sign-ins/{signInId}/terms")
    public ResponseEntity<MobileSignInResponse> terms(@PathVariable String signInId,
                                                      @Valid @RequestBody TermsRequest request) {
        return respond(signIns.acceptTerms(
                new SignInIdentifier(signInId), SignInChannel.MOBILE, new TermsVersion(request.version())));
    }

    /**
     * Reprend une session refusée au rafraîchissement ({@code interaction_required}) sans nouveau code : l'ancienne
     * autorisation est retirée, puis le joueur fait ses actions requises et reçoit de nouveaux jetons.
     */
    @PostMapping("/resume")
    public ResponseEntity<MobileSignInResponse> resume(@Valid @RequestBody ResumeRequest request) {
        String userId = authorizationRevocationService
                .takeOver(request.refreshToken(), properties.auth().mobile().clientId())
                .orElseThrow(() -> new OAuth2AuthenticationException(new OAuth2Error("invalid_grant")));
        logger.info("Mobile session resumed: userId={}", userId);
        return respond(signIns.start(new UserIdentifier(userId), SignInChannel.MOBILE));
    }

    /**
     * Révoque l'autorisation OAuth2 associée au refresh token (pas de cookie mobile).
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody(required = false) LogoutRequest request) {
        if (request != null && StringUtils.hasText(request.refreshToken())) {
            authorizationRevocationService.revoke(request.refreshToken());
        }
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<MobileSignInResponse> respond(SignInUseCase.SignInResult result) {
        MobileSignInResponse.Tokens tokens = null;
        if (result.granted()) {
            tokens = tokens(result.userId(), result.email());
        }
        String signInId = result.signInId() == null ? null : result.signInId().value();
        String termsVersion = result.termsVersion() == null ? null : result.termsVersion().value();
        MobileSignInResponse response = new MobileSignInResponse(result.outcome(), result.userId().value(),
                result.email().value(), signInId, result.actions(), termsVersion, tokens);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(response);
    }

    private MobileSignInResponse.Tokens tokens(UserIdentifier userId, EmailAddress email) {
        UserPrincipal principal = new UserPrincipal(userId.value(), email.value(), roles.forUser(userId));
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities());
        NativeTokenIssuer.IssuedTokens tokens = nativeTokenIssuer.issue(
                authentication,
                properties.auth().mobile().clientId()
        );
        return new MobileSignInResponse.Tokens(
                tokens.accessToken(), tokens.refreshToken(), tokens.tokenType(), tokens.expiresIn());
    }
}
