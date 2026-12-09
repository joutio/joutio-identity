package com.joutio.identity.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Instantané du profil signalé au moment du dépôt : permet à l'administration de voir ce qui
 * était affiché même si le pseudonyme ou l'avatar ont changé depuis.
 */
public record UserReportSnapshot(
        String pseudonym,
        String avatarOptions
) implements ValueObject {
}
