package com.joutio.identity.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'une connexion en cours ({@code SignIn}). Jamais nul ni vide ; sérialisé comme sa valeur. */
public record SignInIdentifier(String value) implements Identifier {

    public SignInIdentifier {
        IdentifierProblems.requireValue(value, SignInIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
