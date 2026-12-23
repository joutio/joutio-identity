package com.joutio.identity.domain.model;

import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Une connexion en cours : le joueur a prouvé son identité (code ou jeton social) mais doit encore faire ses actions
 * requises avant de recevoir un jeton. Comme {@link LoginCode}, elle n'est pas un fait du compte : seuls la date de
 * naissance et les CGU acceptées le sont.
 *
 * @param pendingActions les actions qui restent, dans leur ordre
 */
public record SignIn(SignInIdentifier signInId,
                     UserIdentifier userId,
                     SignInChannel channel,
                     List<RequiredAction> pendingActions,
                     Instant expiresAt) implements ValueObject {

    public SignIn {
        pendingActions = List.copyOf(pendingActions);
    }

    /** La connexion de {@code userId} qui commence à {@code now} avec ses actions requises. */
    public static SignIn start(SignInIdentifier signInId,
                               UserIdentifier userId,
                               SignInChannel channel,
                               List<RequiredAction> actions,
                               Instant now) {
        return new SignIn(signInId, userId, channel, actions, now.plus(SignInRules.TTL));
    }

    public boolean expired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /** La connexion une fois {@code action} faite ; sans effet si elle ne restait pas. */
    public SignIn complete(RequiredAction action) {
        List<RequiredAction> remaining = new ArrayList<>(pendingActions);
        remaining.remove(action);
        return new SignIn(signInId, userId, channel, remaining, expiresAt);
    }

    public boolean completed() {
        return pendingActions.isEmpty();
    }
}
