package com.joutio.identity.domain.model;

import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignInTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

    private final SignIn signIn = SignIn.start(new SignInIdentifier("sign-in-1"), new UserIdentifier("user-1"),
            SignInChannel.MOBILE, List.of(RequiredAction.BIRTH_DATE, RequiredAction.TERMS), NOW);

    @Test
    void isCompletedOnceEveryActionIsDone() {
        SignIn afterBirthDate = signIn.complete(RequiredAction.BIRTH_DATE);

        assertEquals(List.of(RequiredAction.TERMS), afterBirthDate.pendingActions());
        assertFalse(afterBirthDate.completed());
        assertTrue(afterBirthDate.complete(RequiredAction.TERMS).completed());
    }

    @Test
    void anActionNoLongerPending_changesNothing() {
        assertEquals(List.of(RequiredAction.TERMS),
                signIn.complete(RequiredAction.BIRTH_DATE).complete(RequiredAction.BIRTH_DATE).pendingActions());
    }

    @Test
    void expiresAfterItsTtl() {
        assertFalse(signIn.expired(NOW.plus(SignInRules.TTL).minusSeconds(1)));
        assertTrue(signIn.expired(NOW.plus(SignInRules.TTL)));
    }
}
