package com.dayora.timemoney.math;

import java.time.LocalDate;

/**
 * What happened on one day, in the units the busyness score uses.
 *
 * @param scheduledMinutes classes, exams, meetings, study sessions, tasks and events with a time (not shifts)
 * @param shiftMinutes     work shifts
 * @param deadlinesToday   assignments, exams and work tasks due that day
 * @param deadlinesSoon    the same, due in the next two days
 * @param lateMinutes      scheduled time after 22:00 or before 06:00
 */
public record DayLoad(LocalDate date, int scheduledMinutes, int shiftMinutes, int deadlinesToday, int deadlinesSoon,
                      int lateMinutes) {
}
