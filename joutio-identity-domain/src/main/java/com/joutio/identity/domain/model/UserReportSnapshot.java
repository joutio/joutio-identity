package com.joutio.identity.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Instantané du profil signalé au moment du dépôt : l'administration voit le pseudonyme affiché même s'il a changé
 * depuis. L'avatar n'y est pas : une combinaison de traits prédéfinis, sans contenu du joueur à garder en preuve.
 */
public record UserReportSnapshot(String pseudonym) implements ValueObject {
}
