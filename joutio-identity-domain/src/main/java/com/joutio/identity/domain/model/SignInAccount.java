package com.joutio.identity.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Ce que la connexion regarde du compte : son statut, sa suspension, sa date de création, sa date de naissance et la
 * version des CGU acceptée.
 */
public record SignInAccount(AccountStatus status,
                            @Nullable Instant suspendedUntil,
                            Instant createdAt,
                            @Nullable LocalDate birthDate,
                            @Nullable TermsVersion acceptedTerms) implements ValueObject {
}
