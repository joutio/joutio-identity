package com.joutio.identity.domain.model;

/**
 * Ce qu'un joueur doit faire avant de recevoir un jeton, dans cet ordre (les actions requises d'un fournisseur
 * d'identité).
 */
public enum RequiredAction {
    /** Renseigner sa date de naissance : {@value BirthDateRules#MIN_AGE} ans minimum. */
    BIRTH_DATE,
    /** Accepter la version des CGU en vigueur. */
    TERMS
}
