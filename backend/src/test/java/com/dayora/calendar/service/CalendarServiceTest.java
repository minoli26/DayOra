package com.dayora.calendar.service;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.spi.CalendarSource;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.time.AppClock;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class CalendarServiceTest {

    @Test
    void parsesItemIds() {
        UUID id = UUID.randomUUID();
        var plain = CalendarService.ParsedId.parse("MEETING:" + id);
        assertThat(plain.type()).isEqualTo(SourceType.MEETING);
        assertThat(plain.sourceId()).isEqualTo(id);
        assertThat(plain.occurrence()).isNull();

        var occ = CalendarService.ParsedId.parse(CalendarItem.idOf(SourceType.SHIFT, id, LocalDate.of(2026, 12, 18)));
        assertThat(occ.occurrence()).isEqualTo(LocalDate.of(2026, 12, 18));

        assertThatThrownBy(() -> CalendarService.ParsedId.parse("NOPE:" + id)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> CalendarService.ParsedId.parse("garbage")).isInstanceOf(BadRequestException.class);
    }

    @Test
    void pairKeyIsOrderIndependent() {
        CalendarItem a = ConflictDetectorTest.item(SourceType.MEETING, "A", 9, 10, true);
        CalendarItem b = ConflictDetectorTest.item(SourceType.LECTURE, "B", 9, 11, true);
        assertThat(CalendarService.pairKey(a, b)).isEqualTo(CalendarService.pairKey(b, a)).hasSizeLessThanOrEqualTo(200);
    }

    @Test
    void aFailingSourceDoesNotBlankTheCalendar() {
        LocalDate day = LocalDate.of(2026, 12, 18);
        CalendarItem meeting = ConflictDetectorTest.item(SourceType.MEETING, "Standup", 9, 10, true);
        CalendarService service = new CalendarService(List.of(source(SourceType.SHIFT, () -> {
            throw new IllegalStateException("boom");
        }), source(SourceType.MEETING, () -> List.of(meeting))), null, null, null, null, null,
                AppClock.fixed(day, ZoneId.of("Asia/Colombo")), mock(PlatformTransactionManager.class));
        assertThat(service.events(UUID.randomUUID(), day, day, false)).containsExactly(meeting);
        assertThatThrownBy(() -> service.freeSlots(UUID.randomUUID(), day, day.plusDays(63), 30, 10))
                .isInstanceOf(BadRequestException.class);
    }

    private static CalendarSource source(SourceType type, Supplier<List<CalendarItem>> items) {
        return new CalendarSource() {
            @Override
            public Set<SourceType> types() {
                return Set.of(type);
            }

            @Override
            public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
                return items.get();
            }
        };
    }

    @Test
    void rangeIsLimited() {
        LocalDate d = LocalDate.of(2026, 12, 1);
        CalendarService.checkRange(d, d.plusDays(92));
        assertThatThrownBy(() -> CalendarService.checkRange(d, d.plusDays(93))).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> CalendarService.checkRange(d, d.minusDays(1))).isInstanceOf(BadRequestException.class);
    }
}
