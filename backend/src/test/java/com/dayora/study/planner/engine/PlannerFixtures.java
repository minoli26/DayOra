package com.dayora.study.planner.engine;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class PlannerFixtures {

    static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    /** Monday 08:00 local. */
    static final Instant NOW = LocalDate.of(2026, 3, 2).atTime(8, 0).atZone(ZONE).toInstant();

    private PlannerFixtures() {
    }

    static StudyItem assignment(String title, double daysLeft, double weight, double effortHours, int difficulty) {
        return new StudyItem(StudyItem.Kind.ASSIGNMENT, UUID.randomUUID(), UUID.randomUUID(), "SE2020", title,
                NOW.plus(Duration.ofMinutes(Math.round(daysLeft * 1440))), weight, effortHours, 0, difficulty, 0);
    }

    static Instant at(int dayOffset, int hour, int minute) {
        return LocalDate.of(2026, 3, 2).plusDays(dayOffset).atTime(LocalTime.of(hour, minute)).atZone(ZONE).toInstant();
    }

    /** Free time every day from 08:00 to 22:00 except a lecture 10:00-12:00 and a shift 14:00-16:00. */
    static List<GreedyScheduler.Slot> week(int days) {
        List<GreedyScheduler.Slot> out = new ArrayList<>();
        for (int d = 0; d < days; d++) {
            out.add(new GreedyScheduler.Slot(at(d, 8, 0), at(d, 10, 0)));
            out.add(new GreedyScheduler.Slot(at(d, 12, 0), at(d, 14, 0)));
            out.add(new GreedyScheduler.Slot(at(d, 16, 0), at(d, 22, 0)));
        }
        return out;
    }
}
