package com.dayora.calendar.seed;

import com.dayora.calendar.domain.CalendarEvent;
import com.dayora.calendar.model.Category;
import com.dayora.calendar.repository.CalendarEventRepository;
import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

/**
 * The demo's own calendar events (E18): a repeating gym slot, Sunday family lunch and a dentist visit that clashes
 * with Saturday's café shift, so the calendar shows a conflict warning with free alternatives.
 */
@Component
public class CalendarSeedContributor implements SeedContributor {

    private final CalendarEventRepository events;

    public CalendarSeedContributor(CalendarEventRepository events) {
        this.events = events;
    }

    @Override
    public int order() {
        return 70;
    }

    @Override
    public String name() {
        return "calendar events";
    }

    @Override
    public void seed(SeedContext ctx) {
        LocalDate monday = ctx.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        save(ctx, "Gym", Category.PERSONAL, monday.minusWeeks(4), LocalTime.of(18, 0), 60,
                "FREQ=WEEKLY;BYDAY=MO,WE,FR", false, "Campus gym");
        save(ctx, "Family lunch", Category.PERSONAL, monday.plusDays(6).minusWeeks(4), LocalTime.of(12, 30), 120,
                "FREQ=WEEKLY", true, "Home");
        LocalDate saturday = ctx.today().with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
        save(ctx, "Dentist", Category.PERSONAL, saturday, LocalTime.of(11, 0), 45, null, true, "City dental clinic");
    }

    private void save(SeedContext ctx, String title, Category category, LocalDate day, LocalTime time, int minutes,
                      String rule, boolean fixed, String location) {
        CalendarEvent e = new CalendarEvent();
        e.setUserId(ctx.userId());
        e.setTitle(title);
        e.setCategory(category);
        e.setStartAt(day.atTime(time).atZone(ctx.zone()).toInstant());
        e.setEndAt(e.getStartAt().plus(Duration.ofMinutes(minutes)));
        e.setRecurrence(rule);
        e.setFixed(fixed);
        e.setLocation(location);
        events.save(e);
    }
}
