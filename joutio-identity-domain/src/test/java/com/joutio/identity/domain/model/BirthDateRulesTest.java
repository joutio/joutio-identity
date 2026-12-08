package com.joutio.identity.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BirthDateRulesTest {

    @Test
    void today_isUtcDay() {
        assertEquals(LocalDate.parse("2026-11-13"), BirthDateRules.today(Instant.parse("2026-11-13T23:30:00Z")));
    }

    @Test
    void oldEnough_fromTheFifteenthBirthday() {
        LocalDate today = LocalDate.parse("2026-11-13");
        assertTrue(BirthDateRules.oldEnough(LocalDate.parse("2011-11-13"), today));
        assertFalse(BirthDateRules.oldEnough(LocalDate.parse("2011-11-14"), today));
    }
}
