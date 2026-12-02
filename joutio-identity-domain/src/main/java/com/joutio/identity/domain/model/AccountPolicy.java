package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Règles du compte en vigueur, fixées par la configuration d'identity ({@code joutio.account.*}).
 *
 * @param birthDateRequiredSince mise en service de la date de naissance : les comptes créés depuis la renseignent avant
 *                               de jouer ; {@code null} : jamais exigée
 * @param termsVersion           version des CGU en vigueur ({@code joutio-landing}) ; {@code null} ou vide : aucune
 *                               acceptation exigée
 */
public record AccountPolicy(@Nullable Instant birthDateRequiredSince, @Nullable String termsVersion) {

    /** Le joueur a accepté la version en vigueur, ou aucune n'est exigée. */
    public boolean termsUpToDate(@Nullable String acceptedVersion) {
        return termsVersion == null || termsVersion.isBlank() || termsVersion.equals(acceptedVersion);
    }

    /** Version à faire accepter, {@code null} si aucune. */
    public @Nullable String requiredTermsVersion() {
        return termsVersion == null || termsVersion.isBlank() ? null : termsVersion;
    }
}
