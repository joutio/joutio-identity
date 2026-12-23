package com.joutio.identity.infrastructure.config;

import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.infrastructure.properties.AppProperties;
import com.joutio.identity.infrastructure.security.SignInTokenGenerator;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.authorization.token.DelegatingOAuth2TokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.JwtGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2AccessTokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

import java.time.Clock;
import java.util.Set;

/**
 * Générateur de tokens du serveur d'autorisation.
 *
 * <p>Reproduit le {@code DelegatingOAuth2TokenGenerator} par défaut de Spring
 * Authorization Server (JWT signés + générateur d'access token), mais remplace le
 * refresh token generator par {@link PublicClientRefreshTokenGenerator} afin d'émettre
 * des refresh tokens aux clients publics {@code web} et {@code mobile}.</p>
 *
 * <p>Le générateur est décoré par {@link SignInTokenGenerator} : il ne délivre un jeton que selon la décision de
 * connexion (compte suspendu refusé, actions requises d'un joueur avant tout jeton).</p>
 *
 * <p>⚠️ Le customizer JWT ({@code JwtTokenCustomizer}) doit être rattaché explicitement
 * au {@link JwtGenerator} : le générateur par défaut du framework le fait, pas un
 * générateur fourni par l'application.</p>
 */
@Configuration(proxyBeanMethods = false)
public class OAuth2TokenConfig {

    @Bean
    public OAuth2TokenGenerator<?> tokenGenerator(JWKSource<SecurityContext> jwkSource,
                                                  OAuth2TokenCustomizer<JwtEncodingContext> jwtCustomizer,
                                                  UserRepositoryPort userRepositoryPort,
                                                  AccountPolicy accountPolicy,
                                                  AppProperties properties,
                                                  Clock clock) {
        JwtGenerator jwtGenerator = new JwtGenerator(new NimbusJwtEncoder(jwkSource));
        jwtGenerator.setJwtCustomizer(jwtCustomizer);

        OAuth2AccessTokenGenerator accessTokenGenerator = new OAuth2AccessTokenGenerator();

        OAuth2TokenGenerator<?> delegate = new DelegatingOAuth2TokenGenerator(
                jwtGenerator,
                accessTokenGenerator,
                new PublicClientRefreshTokenGenerator());

        return new SignInTokenGenerator(delegate, userRepositoryPort, accountPolicy,
                Set.copyOf(properties.security().toolClients()), clock);
    }
}
