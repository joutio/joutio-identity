package com.joutio.identity.domain.model;

import com.joutio.identity.domain.exception.UserReportProblems;
import org.jmolecules.ddd.types.ValueObject;

/** Le commentaire libre d'un signalement. */
public record ReportComment(String value) implements ValueObject {

    public static final int MAX_LENGTH = 500;

    public ReportComment {
        if (value == null || value.isBlank()) {
            throw new UserReportProblems.InvalidUserReportProblem("A report comment must not be blank");
        }
        value = value.trim();
        if (value.length() > MAX_LENGTH) {
            throw new UserReportProblems.InvalidUserReportProblem("A report comment must not exceed " + MAX_LENGTH
                    + " characters");
        }
    }
}
