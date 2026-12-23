package com.joutio.identity.infrastructure.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Révocation d'une autorisation OAuth2 à partir de son refresh token.
 *
 * <p>Partagé par les logouts web et mobile : la session interactive (cookie) est propre
 * au web, mais la révocation du refresh token est commune.</p>
 */
@Service
public class AuthorizationRevocationService {

    private static final Logger logger = LoggerFactory.getLogger(AuthorizationRevocationService.class);

    private final OAuth2AuthorizationService authorizationService;
    private final RegisteredClientRepository registeredClients;

    public AuthorizationRevocationService(OAuth2AuthorizationService authorizationService,
                                          RegisteredClientRepository registeredClients) {
        this.authorizationService = authorizationService;
        this.registeredClients = registeredClients;
    }

    public void revoke(String refreshToken) {
        OAuth2Authorization authorization =
                authorizationService.findByToken(refreshToken, OAuth2TokenType.REFRESH_TOKEN);
        if (authorization == null) {
            return;
        }
        authorizationService.remove(authorization);
        logger.info("Revoked OAuth2 authorization on logout: principal={}", authorization.getPrincipalName());
    }

    /**
     * Reprise d'une session native : retire l'autorisation encore active de {@code refreshToken} pour le client
     * {@code clientId} et rend son joueur, qui recevra de nouveaux jetons une fois sa connexion reprise. Vide pour un
     * jeton inconnu, expiré ou d'un autre client.
     */
    public Optional<String> takeOver(String refreshToken, String clientId) {
        OAuth2Authorization authorization =
                authorizationService.findByToken(refreshToken, OAuth2TokenType.REFRESH_TOKEN);
        RegisteredClient client = registeredClients.findByClientId(clientId);
        if (authorization == null
                || client == null
                || !client.getId().equals(authorization.getRegisteredClientId())
                || authorization.getRefreshToken() == null
                || !authorization.getRefreshToken().isActive()) {
            return Optional.empty();
        }
        authorizationService.remove(authorization);
        return Optional.of(authorization.getPrincipalName());
    }
}
