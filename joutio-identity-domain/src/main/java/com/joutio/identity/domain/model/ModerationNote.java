package com.joutio.identity.domain.model;

import com.joutio.identity.domain.exception.ModerationProblems;
import org.jmolecules.ddd.types.ValueObject;

/** Le mot interne de l'administration sur une suspension, un droit Premium ou un signalement. */
public record ModerationNote(String value) implements ValueObject {

    public static final int MAX_LENGTH = 500;

    public ModerationNote {
        if (value == null || value.isBlank()) {
            throw new ModerationProblems.ModerationNoteEmptyProblem();
        }
        value = value.trim();
        if (value.length() > MAX_LENGTH) {
            throw new ModerationProblems.ModerationNoteTooLongProblem(MAX_LENGTH);
        }
    }
}
