package com.joutio.identity.domain.exception;

import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.util.Map;

/** Problèmes des signalements de joueurs. */
public interface UserReportProblems {

    class UserReportNotFoundProblem extends BaseProblem {
        public UserReportNotFoundProblem(UserReportIdentifier reportId) {
            super("urn:joutio:user:reportNotFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
                    "User report not found", "No user report with id " + reportId,
                    Map.of("reportId", reportId.value()));
        }
    }

    class InvalidUserReportProblem extends BaseProblem {
        public InvalidUserReportProblem(UserReportIdentifier reportId, String detail) {
            super("urn:joutio:user:reportInvalid", ProblemCategory.VALIDATION, "Invalid user report", detail,
                    Map.of("reportId", reportId.value()));
        }
    }
}
