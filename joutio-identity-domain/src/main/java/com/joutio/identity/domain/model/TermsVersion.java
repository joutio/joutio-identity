package com.joutio.identity.domain.model;

import com.joutio.identity.domain.exception.UserProblems;
import org.jmolecules.ddd.types.ValueObject;

/** Une version des CGU, sans espaces autour, jamais vide. */
public record TermsVersion(String value) implements ValueObject {

    public static final int MAX_LENGTH = 32;

    public TermsVersion {
        if (value == null || value.isBlank()) {
            throw new UserProblems.InvalidTermsVersionProblem();
        }
        value = value.trim();
        if (value.length() > MAX_LENGTH) {
            throw new UserProblems.InvalidTermsVersionProblem();
        }
    }
}
