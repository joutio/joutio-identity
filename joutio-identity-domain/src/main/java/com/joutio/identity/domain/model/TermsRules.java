package com.joutio.identity.domain.model;

/** Règles de l'acceptation des CGU. */
public interface TermsRules {

    /** Longueur maximale d'une version des CGU (colonne {@code terms_version}). */
    int MAX_VERSION_LENGTH = 32;
}
