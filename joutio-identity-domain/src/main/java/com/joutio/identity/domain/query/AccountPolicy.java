package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.TermsVersion;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Règles du compte en vigueur, fixées par la configuration d'identity ({@code joutio.account.*}) : le client les
 * applique au compte ({@link User}).
 *
 * @param birthDateRequiredSince les comptes créés depuis renseignent leur date de naissance avant de jouer ;
 *                               {@code null} : jamais exigée
 * @param termsVersion           version des CGU en vigueur ; {@code null} : aucune acceptation exigée
 */
@QueryModel
public record AccountPolicy(@Nullable Instant birthDateRequiredSince, @Nullable TermsVersion termsVersion) {
}
