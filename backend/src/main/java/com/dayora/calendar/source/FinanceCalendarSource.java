package com.dayora.calendar.source;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.spi.CalendarSource;
import com.dayora.common.time.AppClock;
import com.dayora.finance.recurring.service.RecurringService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Bills and expected income as all-day markers (they never block time and can't be dragged). */
@Component
class FinanceCalendarSource implements CalendarSource {

    private final RecurringService recurring;
    private final AppClock clock;

    FinanceCalendarSource(RecurringService recurring, AppClock clock) {
        this.recurring = recurring;
        this.clock = clock;
    }

    @Override
    public Set<SourceType> types() {
        return Set.of(SourceType.BILL, SourceType.INCOME);
    }

    @Override
    public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
        return recurring.calendar(userId, from, to).stream().map(e -> {
            SourceType type = "INCOME".equals(e.sourceType()) ? SourceType.INCOME : SourceType.BILL;
            return new CalendarItem(CalendarItem.idOf(type, e.id(), null), type, e.id(), e.title(),
                    clock.startOfDay(e.start()), clock.startOfDay(e.start().plusDays(1)), true, type.category(),
                    e.color(), false, false, false, false, null, null, null,
                    e.status());
        }).toList();
    }
}
