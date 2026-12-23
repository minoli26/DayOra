package com.dayora.timemoney.service;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.Category;
import com.dayora.calendar.model.SourceType;
import com.dayora.timemoney.math.DayLoad;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BusynessCalendarTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    private static final LocalDate MON = LocalDate.of(2026, 3, 2);

    private static Instant at(LocalDate d, int h, int m) {
        return d.atTime(h, m).atZone(ZONE).toInstant();
    }

    private static CalendarItem item(SourceType type, Instant start, Instant end, boolean blocking) {
        UUID id = UUID.randomUUID();
        return new CalendarItem(type + ":" + id, type, id, type.name(), start, end, false, type.category(), null,
                false, false, false, blocking, null, null, null, null);
    }

    @Test
    void countsScheduledShiftLateAndDeadlines() {
        CalendarItem lecture = item(SourceType.LECTURE, at(MON, 8, 0), at(MON, 10, 0), true);
        CalendarItem shift = item(SourceType.SHIFT, at(MON, 18, 0), at(MON, 23, 0), true);
        CalendarItem due = item(SourceType.ASSIGNMENT, at(MON.plusDays(2), 23, 59), at(MON.plusDays(2), 23, 59), false);
        CalendarItem gym = item(SourceType.ROUTINE, at(MON, 6, 0), at(MON, 7, 0), true);
        List<DayLoad> loads = BusynessCalendar.loads(List.of(lecture, shift, due, gym, lecture), MON, MON.plusDays(2), ZONE);

        DayLoad mon = loads.getFirst();
        assertThat(mon.scheduledMinutes()).isEqualTo(120); // the lecture once, the routine not at all
        assertThat(mon.shiftMinutes()).isEqualTo(300);
        assertThat(mon.lateMinutes()).isEqualTo(60);
        assertThat(mon.deadlinesSoon()).isEqualTo(1); // due within two days
        assertThat(loads.get(1).deadlinesSoon()).isEqualTo(1);
        assertThat(loads.get(2).deadlinesToday()).isEqualTo(1);
    }

    @Test
    void lateMinutesCoverBothSidesOfMidnight() {
        assertThat(BusynessCalendar.lateMinutes(at(MON, 21, 0), at(MON.plusDays(1), 1, 0), ZONE)).isEqualTo(180);
        assertThat(BusynessCalendar.lateMinutes(at(MON, 4, 30), at(MON, 7, 0), ZONE)).isEqualTo(90);
        assertThat(BusynessCalendar.lateMinutes(at(MON, 9, 0), at(MON, 17, 0), ZONE)).isZero();
    }
}
