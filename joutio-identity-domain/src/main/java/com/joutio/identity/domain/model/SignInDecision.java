package com.joutio.identity.domain.model;

import org.jmolecules.ddd.types.ValueObject;

import java.util.List;

/**
 * La décision d'une connexion : son issue et, pour {@link SignInOutcome#ACTIONS_REQUIRED}, les actions requises dans
 * leur ordre (vides sinon).
 */
public record SignInDecision(SignInOutcome outcome, List<RequiredAction> actions) implements ValueObject {

    public SignInDecision {
        actions = List.copyOf(actions);
    }

    public static SignInDecision granted() {
        return new SignInDecision(SignInOutcome.GRANTED, List.of());
    }

    public static SignInDecision refused() {
        return new SignInDecision(SignInOutcome.REFUSED, List.of());
    }

    public static SignInDecision actionsRequired(List<RequiredAction> actions) {
        return new SignInDecision(SignInOutcome.ACTIONS_REQUIRED, actions);
    }
}
