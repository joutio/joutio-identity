package com.joutio.identity.infrastructure.security;

import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.model.SignInDecision;
import com.joutio.identity.domain.model.SignInOutcome;
import com.joutio.identity.domain.model.SignInRules;
import com.joutio.identity.domain.query.User;
import com.joutio.microservice.core.domain.model.security.JoutioPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

import java.time.Clock;
import java.util.Set;

/**
 * Délivre un jeton (code échangé, rafraîchissement, jetons natifs) selon la décision de connexion
 * ({@link SignInRules}) : un compte suspendu reçoit {@code invalid_grant account_suspended} ; un joueur à qui il reste
 * des actions requises (CGU changées depuis sa connexion, par exemple) reçoit {@value #INTERACTION_REQUIRED}, l'erreur
 * d'OpenID Connect prévue pour ce cas : son client reprend la connexion ({@code /api/auth/{web,mobile}/resume}).
 *
 * <p>Décorateur du générateur standard. Les outils techniques n'ont pas le parcours joueur : seul le refus vaut pour
 * eux. Les clients M2M ({@code client_credentials}) ne portent pas de {@link JoutioPrincipal} et ne sont jamais
 * concernés.</p>
 */
public class SignInTokenGenerator implements OAuth2TokenGenerator<OAuth2Token> {

    /** Erreur OIDC : l'utilisateur doit interagir avec le serveur d'autorisation avant d'obtenir un jeton. */
    public static final String INTERACTION_REQUIRED = "interaction_required";
    public static final String ACCOUNT_SUSPENDED = "account_suspended";

    private final OAuth2TokenGenerator<?> delegate;
    private final UserRepositoryPort users;
    private final AccountPolicy policy;
    private final Set<String> toolClients;
    private final Clock clock;

    public SignInTokenGenerator(OAuth2TokenGenerator<?> delegate,
                                UserRepositoryPort users,
                                AccountPolicy policy,
                                Set<String> toolClients,
                                Clock clock) {
        this.delegate = delegate;
        this.users = users;
        this.policy = policy;
        this.toolClients = Set.copyOf(toolClients);
        this.clock = clock;
    }

    @Override
    public OAuth2Token generate(OAuth2TokenContext context) {
        // `OAuth2TokenContext#getPrincipal()` est l'Authentication ; le principal métier Joutio est son principal.
        Object principal = context.getPrincipal() == null ? null : context.getPrincipal().getPrincipal();
        if (principal instanceof JoutioPrincipal joutioPrincipal) {
            users.findById(new UserIdentifier(joutioPrincipal.getUserId()))
                    .ifPresent(user -> requireGranted(user, context.getRegisteredClient().getClientId()));
        }
        return (OAuth2Token) delegate.generate(context);
    }

    private void requireGranted(User user, String clientId) {
        SignInDecision decision = SignInRules.decide(user.signInAccount(), policy, clock.instant());
        if (decision.outcome() == SignInOutcome.REFUSED) {
            throw new OAuth2AuthenticationException(new OAuth2Error("invalid_grant", ACCOUNT_SUSPENDED, null));
        }
        if (decision.outcome() == SignInOutcome.ACTIONS_REQUIRED && !toolClients.contains(clientId)) {
            throw new OAuth2AuthenticationException(new OAuth2Error(
                    INTERACTION_REQUIRED, "Required actions are pending: " + decision.actions(), null));
        }
    }
}
