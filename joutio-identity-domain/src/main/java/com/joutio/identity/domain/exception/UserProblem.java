package com.joutio.identity.domain.exception;

import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.util.HashMap;
import java.util.Map;

/** Base des problèmes du compte : l'identifiant du compte concerné est dans le contexte. */
public abstract class UserProblem extends BaseProblem {

    protected UserProblem(String userId,
                          String type,
                          ProblemCategory category,
                          String title,
                          String detail,
                          Map<String, Object> context) {
        super(type, category, title, detail, withUserId(context, userId));
    }

    protected UserProblem(String userId, String type, ProblemCategory category, String title, String detail) {
        this(userId, type, category, title, detail, Map.of());
    }

    private static Map<String, Object> withUserId(Map<String, Object> context, String userId) {
        Map<String, Object> merged = new HashMap<>(context);
        merged.put("userId", userId);
        return merged;
    }
}
