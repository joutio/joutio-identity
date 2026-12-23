package com.joutio.identity.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/** Identifiant du fil de signalements d'un couple joueur signalé × signalant. Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record UserReportThreadIdentifier(String value) implements Identifier {

    public UserReportThreadIdentifier {
        IdentifierProblems.requireValue(value, UserReportThreadIdentifier.class);
    }

    /** Le fil du couple : identifiant déterministe, toutes ses commandes atteignent le même agrégat. */
    public static UserReportThreadIdentifier between(UserIdentifier targetUserId, UserIdentifier reporterId) {
        String seed = targetUserId.value() + "|" + reporterId.value();
        String value = UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)).toString();
        return new UserReportThreadIdentifier(value);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
