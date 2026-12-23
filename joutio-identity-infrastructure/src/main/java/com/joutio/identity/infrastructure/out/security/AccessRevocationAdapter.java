package com.joutio.identity.infrastructure.out.security;

import com.joutio.identity.application.port.out.AccessRevocationPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Révocation des accès d'un compte dans les tables de Spring Session et de Spring Authorization Server. Exception
 * cadrée à la règle « aucune requête écrite à la main » : ces tables appartiennent au framework, qui n'offre pas de
 * suppression par principal ({@code docs/backend/anti-patterns.md}).
 */
@Component
@SecondaryAdapter
public class AccessRevocationAdapter implements AccessRevocationPort {

    private static final Logger logger = LoggerFactory.getLogger(AccessRevocationAdapter.class);

    private final JdbcTemplate jdbc;

    public AccessRevocationAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void revokeAll(UserIdentifier userId) {
        int sessions = jdbc.update("DELETE FROM spring_session WHERE principal_name = ?", userId.value());
        int authorizations = jdbc.update("DELETE FROM oauth2_authorization WHERE principal_name = ?", userId.value());
        int consents = jdbc.update("DELETE FROM oauth2_authorization_consent WHERE principal_name = ?",
                userId.value());
        logger.info("Access revoked for user {}: {} session(s), {} authorization(s), {} consent(s)",
                userId, sessions, authorizations, consents);
    }
}
