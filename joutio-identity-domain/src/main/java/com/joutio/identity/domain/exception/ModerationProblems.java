package com.joutio.identity.domain.exception;

import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.util.Map;

/** Problèmes du mot interne de l'administration ({@code ModerationNote}). */
public interface ModerationProblems {

    class ModerationNoteEmptyProblem extends BaseProblem {
        public ModerationNoteEmptyProblem() {
            super("urn:joutio:moderation:noteEmpty", ProblemCategory.VALIDATION, "Empty note",
                    "A moderation note must not be blank", Map.of());
        }
    }

    class ModerationNoteTooLongProblem extends BaseProblem {
        public ModerationNoteTooLongProblem(int max) {
            super("urn:joutio:moderation:noteTooLong", ProblemCategory.VALIDATION, "Note too long",
                    "A moderation note must not exceed " + max + " characters", Map.of("max", max));
        }
    }
}
