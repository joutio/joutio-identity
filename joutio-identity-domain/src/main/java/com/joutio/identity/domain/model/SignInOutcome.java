package com.joutio.identity.domain.model;

/** L'issue d'une connexion, jugée par {@link SignInRules#decide}. */
public enum SignInOutcome {
    /** Le jeton peut être délivré. */
    GRANTED,
    /** Il reste des actions requises : aucun jeton avant qu'elles soient faites. */
    ACTIONS_REQUIRED,
    /** Compte suspendu ou supprimé : aucun jeton. */
    REFUSED
}
