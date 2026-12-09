package com.joutio.identity.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;

/** Identifiant d'un signalement. Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record UserReportIdentifier(String value) implements Identifier {

    public UserReportIdentifier {
        IdentifierProblems.requireValue(value, UserReportIdentifier.class);
    }

    @Override
    public String toString() {
        return value;
    }
}
