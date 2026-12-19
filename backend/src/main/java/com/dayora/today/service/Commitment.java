package com.dayora.today.service;

import com.dayora.calendar.model.SourceType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Something the user still has to do or pay: a task, a deadline, an exam or a bill, in one common shape.
 *
 * @param id              same id as on the calendar, e.g. {@code WORK_TASK:<uuid>}
 * @param dueAt           null when there is no deadline
 * @param timed           false when only the day matters (bills, to-dos without a time)
 * @param importance      0 to 1
 * @param importanceLabel how the importance is explained to the user, e.g. "High priority"
 * @param cost            amount to pay; null when it costs nothing
 */
public record Commitment(String id, SourceType type, String title, String subtitle, String color, Instant dueAt,
                         boolean timed, double importance, String importanceLabel, BigDecimal cost, String link) {
}
