package com.dayora.finance.recurring.service;

import com.dayora.finance.recurring.domain.RecurringItem;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** E04-01 / E04-02: due-date generation. */
class RecurrenceTest {

    private static RecurringItem item(RecurringItem.Frequency f, int dueDay, LocalDate start, LocalDate end) {
        RecurringItem i = new RecurringItem();
        i.setFrequency(f);
        i.setDueDay((short) dueDay);
        i.setStartDate(start);
        i.setEndDate(end);
        return i;
    }

    @Test
    void monthlyDayIsClampedToShortMonths() {
        var boarding = item(RecurringItem.Frequency.MONTHLY, 31, LocalDate.of(2026, 1, 1), null);
        assertThat(Recurrence.occurrences(boarding, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 4, 30)))
                .containsExactly(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31),
                        LocalDate.of(2027, 4, 30));
    }

    @Test
    void respectsStartAndEndDates() {
        var instalment = item(RecurringItem.Frequency.MONTHLY, 10, LocalDate.of(2026, 11, 15),
                LocalDate.of(2027, 2, 10));
        assertThat(Recurrence.occurrences(instalment, LocalDate.of(2026, 11, 1), LocalDate.of(2027, 12, 31)))
                .containsExactly(LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 10), LocalDate.of(2027, 2, 10));
    }

    @Test
    void weeklyUsesIsoDayOfWeek() {
        var laundry = item(RecurringItem.Frequency.WEEKLY, 7, LocalDate.of(2026, 11, 1), null);
        assertThat(Recurrence.occurrences(laundry, LocalDate.of(2026, 11, 28), LocalDate.of(2026, 12, 13)))
                .containsExactly(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 13));
    }

    @Test
    void yearlyUsesDueMonth() {
        var subscription = item(RecurringItem.Frequency.YEARLY, 29, LocalDate.of(2026, 1, 1), null);
        subscription.setDueMonth((short) 2);
        assertThat(Recurrence.occurrences(subscription, LocalDate.of(2026, 1, 1), LocalDate.of(2028, 12, 31)))
                .containsExactly(LocalDate.of(2026, 2, 28), LocalDate.of(2027, 2, 28), LocalDate.of(2028, 2, 29));
    }

    @Test
    void nextReturnsFirstDueDateOnOrAfterDay() {
        var salary = item(RecurringItem.Frequency.MONTHLY, 25, LocalDate.of(2026, 1, 1), null);
        assertThat(Recurrence.next(salary, LocalDate.of(2026, 11, 28))).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(Recurrence.next(salary, LocalDate.of(2026, 11, 25))).isEqualTo(LocalDate.of(2026, 11, 25));
    }

    @Test
    void reminderOffsetsAreParsedDescending() {
        var i = item(RecurringItem.Frequency.MONTHLY, 1, LocalDate.of(2026, 1, 1), null);
        i.setReminderOffsets("1, 3,7");
        assertThat(i.reminderOffsetList()).containsExactly(7, 3, 1);
    }
}
