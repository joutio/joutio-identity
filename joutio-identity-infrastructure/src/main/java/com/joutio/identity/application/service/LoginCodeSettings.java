package com.joutio.identity.application.service;

import java.util.Locale;

/**
 * Réglages des codes de connexion.
 *
 * @param devFixedCode      code fixe des profils local et E2E (vide : code aléatoire)
 * @param loadTestEmailDomain domaine réservé aux joueurs synthétiques des tests de charge (vide : désactivé)
 * @param loadTestCode      code fixe de ces joueurs, reçu sans email (vide : désactivé)
 */
public record LoginCodeSettings(String devFixedCode, String loadTestEmailDomain, String loadTestCode) {

    public boolean loadTestEnabled() {
        return !loadTestEmailDomain.isBlank() && !loadTestCode.isBlank();
    }

    /** {@code normalizedEmail} appartient au domaine réservé, quand il est actif. */
    public boolean isLoadTestEmail(String normalizedEmail) {
        if (!loadTestEnabled()) {
            return false;
        }
        String domain = loadTestEmailDomain.trim().toLowerCase(Locale.ROOT);
        return normalizedEmail.endsWith("@" + domain);
    }
}
