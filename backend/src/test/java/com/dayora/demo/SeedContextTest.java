package com.dayora.demo;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SeedContextTest {

    private final LocalDate today = LocalDate.of(2026, 12, 16); // a Wednesday

    @Test
    void busyWeeksIncludeAPastAndAnUpcomingExamWeek() {
        SeedContext ctx = SeedContext.create(UUID.randomUUID(), today, ZoneId.of("Asia/Colombo"), 1);
        assertThat(ctx.busyWeeks()).allMatch(d -> d.getDayOfWeek() == java.time.DayOfWeek.MONDAY);
        assertThat(ctx.busyWeeks()).anyMatch(d -> d.isBefore(today)).anyMatch(d -> d.isAfter(today));
        assertThat(ctx.isBusy(LocalDate.of(2026, 11, 25))).isTrue();   // week of Mon 23 Nov
        assertThat(ctx.isBusy(today)).isFalse();
        assertThat(ctx.historyStart()).isEqualTo(LocalDate.of(2026, 8, 1));
    }

    @Test
    void sameSeedGivesTheSameData() {
        SeedContext a = SeedContext.create(UUID.randomUUID(), today, ZoneId.of("Asia/Colombo"), 42);
        SeedContext b = SeedContext.create(UUID.randomUUID(), today, ZoneId.of("Asia/Colombo"), 42);
        for (int i = 0; i < 20; i++) {
            assertThat(a.between(100, 500, 10)).isEqualTo(b.between(100, 500, 10));
        }
    }

    @Test
    void amountsStayInRangeAndAreRounded() {
        SeedContext ctx = SeedContext.create(UUID.randomUUID(), today, ZoneId.of("Asia/Colombo"), 7);
        for (int i = 0; i < 200; i++) {
            int v = ctx.between(40, 70, 5);
            assertThat(v).isBetween(40, 70);
            assertThat(v % 5).isZero();
        }
    }
}
