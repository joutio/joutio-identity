package com.joutio.identity.domain.model;

import com.joutio.identity.domain.exception.ModerationProblems;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

/**
 * La durée d'une décision de l'administration (suspension, droit Premium manuel), comptée depuis l'instant où le
 * handler l'applique : {@code duration} nulle = sans échéance. Une durée va d'une heure à {@value #MAX_DAYS} jours.
 */
public record ModerationTerm(@Nullable Duration duration) implements ValueObject {

    public static final long MAX_DAYS = 3650;

    public ModerationTerm {
        if (duration != null
                && (duration.compareTo(Duration.ofHours(1)) < 0 || duration.compareTo(Duration.ofDays(MAX_DAYS)) > 0)) {
            throw new ModerationProblems.ModerationTermInvalidProblem(MAX_DAYS);
        }
    }

    public static ModerationTerm unlimited() {
        return new ModerationTerm(null);
    }

    public static ModerationTerm of(Duration duration) {
        return new ModerationTerm(duration);
    }

    /** Une durée en heures, sans échéance si elle est absente. */
    public static ModerationTerm ofHours(@Nullable Integer hours) {
        if (hours == null) {
            return unlimited();
        }
        return of(Duration.ofHours(hours));
    }

    /** Une durée en jours, sans échéance si elle est absente. */
    public static ModerationTerm ofDays(@Nullable Integer days) {
        if (days == null) {
            return unlimited();
        }
        return of(Duration.ofDays(days));
    }

    /** L'échéance de la décision appliquée à {@code start}, aucune sans durée. */
    public @Nullable Instant endFrom(Instant start) {
        return duration == null ? null : start.plus(duration);
    }
}
