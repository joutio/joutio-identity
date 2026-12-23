package com.joutio.identity.domain.model;

import com.joutio.identity.domain.exception.ModerationProblems;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ModerationTermTest {

    private static final Instant START = Instant.parse("2026-12-23T10:00:00Z");

    @Test
    void aDuration_endsAfterItsStart() {
        assertEquals(START.plus(Duration.ofDays(7)), ModerationTerm.of(Duration.ofDays(7)).endFrom(START));
    }

    @Test
    void noDuration_neverEnds() {
        assertNull(ModerationTerm.unlimited().endFrom(START));
    }

    @Test
    void hoursAndDays_withoutAValue_neverEnd() {
        assertNull(ModerationTerm.ofHours(null).endFrom(START));
        assertEquals(START.plus(Duration.ofHours(48)), ModerationTerm.ofHours(48).endFrom(START));
        assertEquals(START.plus(Duration.ofDays(30)), ModerationTerm.ofDays(30).endFrom(START));
    }

    @Test
    void aDurationOutsideItsBounds_isRejected() {
        assertThrows(ModerationProblems.ModerationTermInvalidProblem.class,
                () -> ModerationTerm.of(Duration.ofMinutes(59)));
        assertThrows(ModerationProblems.ModerationTermInvalidProblem.class,
                () -> ModerationTerm.of(Duration.ofDays(ModerationTerm.MAX_DAYS + 1)));
    }
}
