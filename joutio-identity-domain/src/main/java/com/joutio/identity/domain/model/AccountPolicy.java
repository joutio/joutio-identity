package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Règles du compte en vigueur, fixées par la configuration d'identity ({@code joutio.account.*}) et servies telles
 * quelles ({@code GetAccountPolicyQuery}) : le client les applique au compte ({@link User}).
 *
 * <ul>
 *   <li>date de naissance exigée : {@code birthDate} nulle et {@code createdAt} au plus tôt
 *       {@code birthDateRequiredSince} ;</li>
 *   <li>CGU à jour : {@code termsVersion} absente, ou égale au {@code termsVersion} du compte.</li>
 * </ul>
 *
 * @param birthDateRequiredSince mise en service de la date de naissance : les comptes créés depuis la renseignent avant
 *                               de jouer ; {@code null} : jamais exigée
 * @param termsVersion           version des CGU en vigueur ({@code joutio-landing}) ; {@code null} : aucune
 *                               acceptation exigée
 */
public record AccountPolicy(@Nullable Instant birthDateRequiredSince, @Nullable String termsVersion) {
}
