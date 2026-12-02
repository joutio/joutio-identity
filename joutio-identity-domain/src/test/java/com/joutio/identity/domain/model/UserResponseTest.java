package com.joutio.identity.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserResponseTest {

    private static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");

    private final UserResponse active = UserResponse.of(
            new User("u1", "u1@joutio.io", Set.of(), NOW).withVersion(3));

    @Test
    void exposes_the_account_without_private_data() {
        assertEquals(new UserResponse("u1", AccountStatus.ACTIVE, null, null, null, null, 3), active);
    }

    @Test
    void exposes_the_current_suspension_and_premium() {
        UserSuspension suspension = new UserSuspension("s1", UserSuspensionReason.SPAM, "note", "admin", NOW,
                NOW.plusSeconds(3600), null, null, null, null);
        UserResponse suspended = UserResponse.of(new User("u1", "u1@joutio.io", Set.of(), NOW)
                .withStatus(AccountStatus.SUSPENDED, suspension)
                .withPremium(new UserPremium(PremiumSource.MANUAL, null, "admin", NOW))
                .withVersion(4));

        assertTrue(suspended.suspended(NOW));
        assertFalse(suspended.suspended(NOW.plusSeconds(7200)));
        assertEquals(UserSuspensionReason.SPAM, suspended.suspensionReason());
        assertEquals(PremiumSource.MANUAL, suspended.premiumSource());
        assertEquals(4, suspended.version());
    }

    @Test
    void premium_is_effective_only_when_granted_unexpired_and_on_an_active_account() {
        assertFalse(response(AccountStatus.ACTIVE, null, null).premium(NOW));
        assertTrue(response(AccountStatus.ACTIVE, PremiumSource.MANUAL, NOW.plusSeconds(86_400)).premium(NOW));
        assertTrue(response(AccountStatus.ACTIVE, PremiumSource.MANUAL, null).premium(NOW));
        assertFalse(response(AccountStatus.ACTIVE, PremiumSource.MANUAL, NOW.minusSeconds(1)).premium(NOW));
        assertFalse(response(AccountStatus.SUSPENDED, PremiumSource.MANUAL, null).premium(NOW));
        assertFalse(response(AccountStatus.DELETED, PremiumSource.MANUAL, null).premium(NOW));
    }

    private static UserResponse response(AccountStatus status, PremiumSource source, Instant premiumUntil) {
        return new UserResponse("u1", status, null, null, source, premiumUntil, 1);
    }
}
