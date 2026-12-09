package com.joutio.identity.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PremiumRulesTest {

    private static final Instant NOW = Instant.parse("2026-01-15T00:00:00Z");

    @Test
    void noGrant_isInactive() {
        assertFalse(PremiumRules.isActive(null, null, NOW));
    }

    @Test
    void grantWithoutEnd_isActive() {
        assertTrue(PremiumRules.isActive(PremiumSource.MANUAL, null, NOW));
    }

    @Test
    void futureEnd_isActive_pastEnd_isNot() {
        assertTrue(PremiumRules.isActive(PremiumSource.MANUAL, NOW.plusSeconds(1), NOW));
        assertFalse(PremiumRules.isActive(PremiumSource.MANUAL, NOW, NOW));
    }

    @Test
    void suspendedOrDeletedAccount_isNeverEffective() {
        assertFalse(PremiumRules.isEffective(AccountStatus.SUSPENDED, null, PremiumSource.MANUAL, null, NOW));
        assertFalse(PremiumRules.isEffective(AccountStatus.DELETED, null, PremiumSource.MANUAL, null, NOW));
        assertTrue(PremiumRules.isEffective(AccountStatus.ACTIVE, null, PremiumSource.MANUAL, null, NOW));
    }

    @Test
    void expiredSuspension_doesNotBlockPremium() {
        assertTrue(PremiumRules.isEffective(AccountStatus.SUSPENDED, NOW.minusSeconds(1), PremiumSource.MANUAL, null,
                NOW));
    }
}
