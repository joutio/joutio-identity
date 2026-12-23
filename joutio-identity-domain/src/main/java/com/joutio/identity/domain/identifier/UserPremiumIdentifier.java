package com.joutio.identity.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'un droit Premium accordé à un compte. Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record UserPremiumIdentifier(String value) implements Identifier {

    public UserPremiumIdentifier {
        IdentifierProblems.requireValue(value, UserPremiumIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
