package com.dayora.common.time;

import com.dayora.common.config.DayoraProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Single source of "now" and of the app time zone (default Asia/Colombo). Injecting this instead of calling
 * {@code LocalDate.now()} keeps date logic deterministic and unit-testable.
 */
@Component
public class AppClock {

    private final Clock clock;

    @Autowired
    public AppClock(DayoraProperties props) {
        this(Clock.system(ZoneId.of(props.timezone())));
    }

    public AppClock(Clock clock) {
        this.clock = clock;
    }

    /** A clock frozen at noon of the given date – handy in unit tests. */
    public static AppClock fixed(LocalDate date, ZoneId zone) {
        return new AppClock(Clock.fixed(date.atTime(12, 0).atZone(zone).toInstant(), zone));
    }

    public static AppClock fixed(Instant instant, ZoneId zone) {
        return new AppClock(Clock.fixed(instant, zone));
    }

    public ZoneId zone() {
        return clock.getZone();
    }

    public Instant now() {
        return clock.instant();
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public ZonedDateTime zonedNow() {
        return ZonedDateTime.now(clock);
    }

    /** First instant of the given local date in the app zone. */
    public Instant startOfDay(LocalDate date) {
        return date.atStartOfDay(zone()).toInstant();
    }

    public LocalDate toLocalDate(Instant instant) {
        return instant.atZone(zone()).toLocalDate();
    }
}
