package com.joutio.identity.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Règles du compte en vigueur, fixées par la configuration d'identity ({@code joutio.account.*}) : {@link SignInRules}
 * en tire les actions requises avant la délivrance d'un jeton.
 *
 * @param birthDateRequiredSince les comptes créés depuis renseignent leur date de naissance ; {@code null} : jamais
 *                               exigée
 * @param termsVersion           version des CGU en vigueur ; {@code null} : aucune acceptation exigée
 */
public record AccountPolicy(@Nullable Instant birthDateRequiredSince,
                            @Nullable TermsVersion termsVersion) implements ValueObject {
}
