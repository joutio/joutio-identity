package com.joutio.identity.domain.model;

import com.joutio.identity.domain.exception.UserProblems;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Locale;

/** L'adresse e-mail d'un compte, sans espaces autour et en minuscules : deux saisies d'une même adresse sont égales. */
public record EmailAddress(String value) implements ValueObject {

    public EmailAddress {
        if (value == null || !value.contains("@")) {
            throw new UserProblems.InvalidEmailFormatProblem(value);
        }
        value = value.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("@") || value.endsWith("@")) {
            throw new UserProblems.InvalidEmailFormatProblem(value);
        }
    }
}
