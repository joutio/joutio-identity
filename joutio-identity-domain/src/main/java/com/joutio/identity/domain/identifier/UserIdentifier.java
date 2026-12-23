package com.joutio.identity.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'un compte. Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record UserIdentifier(String value) implements Identifier {

    public UserIdentifier {
        IdentifierProblems.requireValue(value, UserIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
