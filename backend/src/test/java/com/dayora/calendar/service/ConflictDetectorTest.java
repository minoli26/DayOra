package com.dayora.calendar.service;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.SourceType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ConflictDetectorTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);

    static CalendarItem item(SourceType type, String title, int h1, int h2, boolean blocking) {
        UUID id = UUID.randomUUID();
        return new CalendarItem(CalendarItem.idOf(type, id, null), type, id, title,
                DAY.atTime(h1, 0).atZone(ZONE).toInstant(), DAY.atTime(h2, 0).atZone(ZONE).toInstant(), false,
                type.category(), null, false, false, true, blocking, null, null, null, null);
    }

    @Test
    void touchingItemsDoNotOverlap() {
        Instant a = Instant.parse("2026-12-18T04:00:00Z");
        Instant b = Instant.parse("2026-12-18T05:00:00Z");
        Instant c = Instant.parse("2026-12-18T06:00:00Z");
        assertThat(ConflictDetector.overlaps(a, b, b, c)).isFalse();
        assertThat(ConflictDetector.overlaps(a, c, b, c)).isTrue();
    }

    @Test
    void findsEveryOverlappingPairButIgnoresNonBlocking() {
        CalendarItem lecture = item(SourceType.LECTURE, "Lecture", 9, 11, true);
        CalendarItem meeting = item(SourceType.MEETING, "Meeting", 10, 12, true);
        CalendarItem shift = item(SourceType.SHIFT, "Shift", 10, 13, true);
        CalendarItem deadline = item(SourceType.ASSIGNMENT, "Due", 10, 10, false);
        CalendarItem later = item(SourceType.CUSTOM, "Gym", 13, 14, true);

        List<ConflictDetector.Clash> clashes = ConflictDetector.clashes(
                List.of(later, deadline, shift, meeting, lecture));

        assertThat(clashes).hasSize(3);
        assertThat(clashes).extracting(c -> c.first().title() + "/" + c.second().title() + "/" + c.overlapMinutes())
                .containsExactlyInAnyOrder("Lecture/Meeting/60", "Lecture/Shift/60", "Meeting/Shift/120");
    }

    @Test
    void overlappingIgnoresTheMovedItemAndItsOccurrences() {
        CalendarItem a = item(SourceType.MEETING, "A", 9, 10, true);
        CalendarItem b = item(SourceType.MEETING, "B", 9, 10, true);
        assertThat(ConflictDetector.overlapping(List.of(a, b), a.start(), a.end(), a.id())).containsExactly(b);
        assertThat(ConflictDetector.sameItem("SHIFT:x@2026-12-18", "SHIFT:x")).isTrue();
        assertThat(ConflictDetector.sameItem("SHIFT:x@2026-12-18", "SHIFT:x@2026-12-19")).isFalse();
    }
}
