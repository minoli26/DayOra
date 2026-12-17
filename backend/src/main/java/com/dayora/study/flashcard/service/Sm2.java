package com.dayora.study.flashcard.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The SM-2 spaced repetition algorithm (E13-03).
 * <ul>
 *     <li>Quality below 3 (Again): the card starts over and comes back tomorrow.</li>
 *     <li>Otherwise the interval is 1 day, then 6 days, then the previous interval times the ease factor.</li>
 *     <li>The ease factor changes by 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02) and never drops below 1.3.</li>
 * </ul>
 * With "Good" every time the ease stays 2.5 and the intervals are 1, 6, 15, 38 days.
 */
public final class Sm2 {

    public static final BigDecimal MIN_EASE = new BigDecimal("1.30");

    private Sm2() {
    }

    public record State(BigDecimal easeFactor, int intervalDays, int repetitions) {
    }

    public static State next(State s, int quality) {
        if (quality < 0 || quality > 5) {
            throw new IllegalArgumentException("quality must be 0..5");
        }
        int interval;
        int repetitions;
        if (quality < 3) {
            repetitions = 0;
            interval = 1;
        } else {
            interval = switch (s.repetitions()) {
                case 0 -> 1;
                case 1 -> 6;
                default -> BigDecimal.valueOf(s.intervalDays()).multiply(s.easeFactor())
                        .setScale(0, RoundingMode.HALF_UP).intValueExact();
            };
            repetitions = s.repetitions() + 1;
        }
        int d = 5 - quality;
        BigDecimal delta = BigDecimal.valueOf(0.1 - d * (0.08 + d * 0.02));
        BigDecimal ease = s.easeFactor().add(delta).setScale(2, RoundingMode.HALF_UP);
        if (ease.compareTo(MIN_EASE) < 0) {
            ease = MIN_EASE;
        }
        return new State(ease, interval, repetitions);
    }
}
