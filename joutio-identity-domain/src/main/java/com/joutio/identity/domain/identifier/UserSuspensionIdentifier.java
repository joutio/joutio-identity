package com.joutio.identity.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'une suspension de compte. Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record UserSuspensionIdentifier(String value) implements Identifier {

    public UserSuspensionIdentifier {
        IdentifierProblems.requireValue(value, UserSuspensionIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
