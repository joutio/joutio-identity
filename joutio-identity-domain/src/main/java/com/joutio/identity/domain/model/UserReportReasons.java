package com.joutio.identity.domain.model;

import com.joutio.identity.domain.exception.UserReportProblems;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Set;

/** Les raisons d'un signalement, au moins une. */
public record UserReportReasons(Set<UserReportReason> values) implements ValueObject {

    public UserReportReasons {
        if (values == null || values.isEmpty()) {
            throw new UserReportProblems.InvalidUserReportProblem("At least one report reason is required");
        }
        values = Set.copyOf(values);
    }
}
