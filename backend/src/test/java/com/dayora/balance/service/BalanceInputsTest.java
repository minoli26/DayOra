package com.dayora.balance.service;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BalanceInputsTest {

    private static Instant t(String hhmm) {
        return Instant.parse("2026-12-15T" + hhmm + ":00Z");
    }

    @Test
    void overlappingIntervalsAreCountedOnceAndClippedToTheWindow() {
        List<Instant[]> busy = List.of(
                new Instant[]{t("22:00"), t("23:30")},
                new Instant[]{t("23:00"), t("23:45")},   // overlaps the first
                new Instant[]{t("10:00"), t("11:00")});  // outside the window
        assertThat(BalanceInputs.overlap(busy, t("23:00"), t("23:59"))).isEqualTo(45);
        assertThat(BalanceInputs.overlap(busy, t("21:00"), t("23:59"))).isEqualTo(105);
        assertThat(BalanceInputs.overlap(List.of(), t("21:00"), t("23:59"))).isZero();
    }
}
