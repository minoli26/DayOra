package com.dayora.calendar.service;

import com.dayora.calendar.service.FreeSlotFinder.Interval;
import com.dayora.calendar.service.FreeSlotFinder.WakingHours;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FreeSlotFinderTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);
    private static final WakingHours HOURS = new WakingHours(LocalTime.of(8, 0), LocalTime.of(18, 0));

    private static Instant at(int hour, int minute) {
        return DAY.atTime(hour, minute).atZone(ZONE).toInstant();
    }

    private static Interval iv(int h1, int m1, int h2, int m2) {
        return new Interval(at(h1, m1), at(h2, m2));
    }

    @Test
    void wholeDayIsFreeWithNoBusyTime() {
        List<Interval> free = FreeSlotFinder.find(List.of(), DAY, DAY, HOURS, ZONE, Duration.ZERO,
                Duration.ofMinutes(30), null);
        assertThat(free).containsExactly(iv(8, 0, 18, 0));
    }

    @Test
    void subtractsBusyBlocksWithBuffer() {
        List<Interval> busy = List.of(iv(10, 0, 11, 0), iv(10, 30, 12, 0), iv(15, 0, 16, 0));
        List<Interval> free = FreeSlotFinder.find(busy, DAY, DAY, HOURS, ZONE, Duration.ofMinutes(10),
                Duration.ofMinutes(30), null);
        assertThat(free).containsExactly(iv(8, 0, 9, 50), iv(12, 10, 14, 50), iv(16, 10, 18, 0));
    }

    @Test
    void dropsGapsShorterThanMinimumAndPastTime() {
        List<Interval> busy = List.of(iv(9, 0, 12, 0), iv(12, 20, 17, 0));
        List<Interval> free = FreeSlotFinder.find(busy, DAY, DAY, HOURS, ZONE, Duration.ZERO,
                Duration.ofMinutes(30), at(8, 45));
        assertThat(free).containsExactly(iv(17, 0, 18, 0));
    }

    @Test
    void busyBlockCoveringTheWholeDayLeavesNothing() {
        List<Interval> free = FreeSlotFinder.find(List.of(iv(6, 0, 20, 0)), DAY, DAY, HOURS, ZONE, Duration.ZERO,
                Duration.ofMinutes(15), null);
        assertThat(free).isEmpty();
    }

    @Test
    void sleepWindowAfterMidnightKeepsLateEvening() {
        WakingHours h = WakingHours.fromSleepWindow(LocalTime.of(1, 0), LocalTime.of(7, 0));
        List<Interval> free = FreeSlotFinder.find(List.of(), DAY, DAY, h, ZONE, Duration.ZERO, Duration.ofMinutes(30),
                null);
        assertThat(free).containsExactly(new Interval(at(7, 0), DAY.plusDays(1).atTime(1, 0).atZone(ZONE).toInstant()));
        assertThat(WakingHours.fromSleepWindow(null, LocalTime.of(7, 0))).isEqualTo(WakingHours.DEFAULT);
    }

    @Test
    void nearestPicksClosestNonOverlappingSlotsOnGrid() {
        List<Interval> free = List.of(iv(8, 0, 9, 0), iv(13, 7, 15, 0), iv(17, 0, 18, 0));
        List<Interval> picks = FreeSlotFinder.nearest(free, at(14, 0), Duration.ofMinutes(60), 3, 15);
        // 13:15 would overlap the 14:00 pick, so the next gaps are used instead
        assertThat(picks).containsExactly(iv(14, 0, 15, 0), iv(17, 0, 18, 0), iv(8, 0, 9, 0));
        assertThat(FreeSlotFinder.nearest(free, at(13, 0), Duration.ofMinutes(60), 1, 15))
                .containsExactly(iv(13, 15, 14, 15));
    }

    @Test
    void gapEndingOffGridUsesLastGridStart() {
        // free until 09:50: a 60-minute block can start at 08:45 at the latest
        List<Interval> picks = FreeSlotFinder.nearest(List.of(iv(6, 0, 9, 50)), at(10, 0), Duration.ofMinutes(60), 1, 15);
        assertThat(picks).containsExactly(iv(8, 45, 9, 45));
    }

    @Test
    void mergeJoinsTouchingIntervals() {
        assertThat(FreeSlotFinder.merge(List.of(iv(11, 0, 12, 0), iv(9, 0, 10, 0), iv(10, 0, 10, 30))))
                .containsExactly(iv(9, 0, 10, 30), iv(11, 0, 12, 0));
    }
}
