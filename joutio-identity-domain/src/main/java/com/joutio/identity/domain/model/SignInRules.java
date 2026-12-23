package com.joutio.identity.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * La seule décision de délivrer un jeton, appelée par la connexion par code, la connexion sociale et le
 * rafraîchissement : un compte suspendu ou supprimé est refusé ; sinon les actions requises par la politique en
 * vigueur passent avant le jeton.
 */
public final class SignInRules {

    /** Durée d'une connexion en cours ({@code SignIn}) pour faire ses actions requises. */
    public static final Duration TTL = Duration.ofMinutes(15);

    private SignInRules() {
    }

    public static SignInDecision decide(SignInAccount account, AccountPolicy policy, Instant now) {
        if (account.status() == AccountStatus.DELETED
                || AccountStatusRules.isSuspended(account.status(), account.suspendedUntil(), now)) {
            return SignInDecision.refused();
        }
        List<RequiredAction> actions = requiredActions(account, policy);
        if (actions.isEmpty()) {
            return SignInDecision.granted();
        }
        return SignInDecision.actionsRequired(actions);
    }

    /**
     * Les actions requises, dans l'ordre : la date de naissance d'un compte créé depuis qu'elle est exigée, puis les
     * CGU en vigueur si la version acceptée diffère (y compris pour un compte déjà validé, quand les CGU changent).
     */
    public static List<RequiredAction> requiredActions(SignInAccount account, AccountPolicy policy) {
        List<RequiredAction> actions = new ArrayList<>();
        Instant birthDateRequiredSince = policy.birthDateRequiredSince();
        if (birthDateRequiredSince != null
                && account.birthDate() == null
                && !account.createdAt().isBefore(birthDateRequiredSince)) {
            actions.add(RequiredAction.BIRTH_DATE);
        }
        TermsVersion termsVersion = policy.termsVersion();
        if (termsVersion != null && !termsVersion.equals(account.acceptedTerms())) {
            actions.add(RequiredAction.TERMS);
        }
        return List.copyOf(actions);
    }
}
