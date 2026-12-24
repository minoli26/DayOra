package com.dayora.balance.math;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything the score needs about one week (Monday to Sunday, or Monday to yesterday for the current week).
 *
 * @param days            days counted (7, fewer for the current week)
 * @param lateNights      nights with something scheduled or studied inside the sleep window
 * @param lateNightDates  those nights, for the suggestion
 * @param restDays        days with at least two free waking hours
 * @param habitTarget     check-ins the habits aimed for in these days
 */
public record WeekInputs(LocalDate weekStart, int days,
                         List<BudgetUse> budgets, List<GoalPace> goals,
                         int tasksDue, int tasksOnTime, List<String> lateTasks,
                         int plannedStudyMinutes, int studiedMinutes, Double quizAverage, int quizAttempts,
                         int lateNights, List<LocalDate> lateNightDates, int restDays, int habitDone, int habitTarget) {

    /** A budget and the spending from the start of its week or month to the end of the counted days. */
    public record BudgetUse(String name, double limit, double spent) {
    }

    /** A savings goal: saved at the end of the week against what the plan expected by then. */
    public record GoalPace(String name, double saved, double expected) {
    }
}
