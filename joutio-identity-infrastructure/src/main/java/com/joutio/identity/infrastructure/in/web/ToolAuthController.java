package com.joutio.identity.infrastructure.in.web;

import com.joutio.identity.application.port.in.PasswordlessAuthUseCase;
import com.joutio.identity.application.port.in.SignInUseCase;
import com.joutio.identity.infrastructure.security.WebSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexion par code de la page des outils techniques ({@code HostedSignIn}) : les outils n'ont pas le parcours
 * joueur, seul le refus d'un compte suspendu compte. La session ouverte reprend ensuite l'autorisation de l'outil.
 */
@RestController
@RequestMapping("/api/auth/tools")
@PrimaryAdapter
public class ToolAuthController {

    private static final Logger logger = LoggerFactory.getLogger(ToolAuthController.class);

    private final PasswordlessAuthUseCase passwordlessAuthUseCase;
    private final SignInUseCase signIns;
    private final WebSessionService webSessionService;

    public ToolAuthController(PasswordlessAuthUseCase passwordlessAuthUseCase,
                              SignInUseCase signIns,
                              WebSessionService webSessionService) {
        this.passwordlessAuthUseCase = passwordlessAuthUseCase;
        this.signIns = signIns;
        this.webSessionService = webSessionService;
    }

    /** Vérifie le code et ouvre la session identity de l'outil (cookie {@code AUTH_TX}). */
    @PostMapping("/login-with-code")
    public ResponseEntity<Void> loginWithCode(@Valid @RequestBody LoginWithCodeRequest request,
                                              HttpServletRequest httpRequest,
                                              HttpServletResponse httpResponse) {
        PasswordlessAuthUseCase.AuthenticatedUser user =
                passwordlessAuthUseCase.verifyCode(request.email(), request.code());
        signIns.requireAdmissible(user.userId());
        webSessionService.establishSession(user.userId(), user.email(), httpRequest, httpResponse);
        logger.info("Tool session established via login code: userId={}", user.userId());
        return ResponseEntity.noContent().build();
    }
}
