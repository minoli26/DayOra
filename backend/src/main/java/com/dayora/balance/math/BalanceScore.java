package com.dayora.balance.math;

import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Life Balance Score (E26-01, E26-02, E26-05). Pure and unit-tested. Every part is 0-1, a dimension is 0-100.
 * A part without data is left out and the other parts of the dimension share its weight; a dimension without data
 * is left out of the overall score in the same way.
 * <pre>
 * Financial health = 100 x (0.6 budget adherence + 0.4 savings pace)
 *     adherence per budget = 1 when spending so far in its week or month stays within the limit,
 *                            else 1 - overspend / limit (at least 0)
 *     savings pace per goal = saved / expected by the end of the week (at most 1)
 * Productivity     = 100 x tasks, assignments and personal to-dos done on time / those due
 * Learning         = 100 x (0.6 study vs plan + 0.4 quiz average)
 *     study vs plan = studied minutes / planned minutes (at most 1; 1 when studying without a plan)
 * Well-being       = 100 x (0.4 sleep window kept + 0.3 rest + 0.3 habits)
 *     sleep = 1 - late nights / nights, rest = days with two free waking hours / days,
 *     habits = check-ins / weekly targets (at most 1)
 * Score            = sum(weight x dimension) / sum(weights of the dimensions with data)
 * </pre>
 */
public final class BalanceScore {

    private BalanceScore() {
    }

    /** One part of a dimension, e.g. budget adherence 0.8 with weight 0.6. */
    public record Part(String name, double value, double weight) {
    }

    /** A dimension score with its parts; {@code score} is null when no part had data. */
    public record DimensionScore(Dimension dimension, Integer score, List<Part> parts) {
    }

    public record Suggestion(Dimension dimension, int score, String title, String reason, String action, String link) {
    }

    public static Map<Dimension, DimensionScore> dimensions(WeekInputs in) {
        Map<Dimension, DimensionScore> out = new EnumMap<>(Dimension.class);
        out.put(Dimension.FINANCIAL, financial(in));
        out.put(Dimension.PRODUCTIVITY, productivity(in));
        out.put(Dimension.LEARNING, learning(in));
        out.put(Dimension.WELLBEING, wellbeing(in));
        return out;
    }

    static DimensionScore financial(WeekInputs in) {
        List<Part> parts = new ArrayList<>();
        if (!in.budgets().isEmpty()) {
            parts.add(new Part("Budgets kept", in.budgets().stream().mapToDouble(BalanceScore::adherence).average()
                    .orElse(0), 0.6));
        }
        List<WeekInputs.GoalPace> goals = in.goals().stream().filter(g -> g.expected() > 0).toList();
        if (!goals.isEmpty()) {
            parts.add(new Part("Savings on pace", goals.stream()
                    .mapToDouble(g -> Math.min(1, Math.max(0, g.saved() / g.expected()))).average().orElse(0), 0.4));
        }
        return score(Dimension.FINANCIAL, parts);
    }

    static double adherence(WeekInputs.BudgetUse b) {
        if (b.limit() <= 0 || b.spent() <= b.limit()) {
            return 1;
        }
        return Math.max(0, 1 - (b.spent() - b.limit()) / b.limit());
    }

    static DimensionScore productivity(WeekInputs in) {
        List<Part> parts = new ArrayList<>();
        if (in.tasksDue() > 0) {
            parts.add(new Part("Done on time", (double) in.tasksOnTime() / in.tasksDue(), 1));
        }
        return score(Dimension.PRODUCTIVITY, parts);
    }

    static DimensionScore learning(WeekInputs in) {
        List<Part> parts = new ArrayList<>();
        if (in.plannedStudyMinutes() > 0) {
            parts.add(new Part("Study vs plan", Math.min(1, (double) in.studiedMinutes() / in.plannedStudyMinutes()), 0.6));
        } else if (in.studiedMinutes() > 0) {
            parts.add(new Part("Study vs plan", 1, 0.6));
        }
        if (in.quizAverage() != null) {
            parts.add(new Part("Quiz average", Math.max(0, Math.min(1, in.quizAverage() / 100)), 0.4));
        }
        return score(Dimension.LEARNING, parts);
    }

    static DimensionScore wellbeing(WeekInputs in) {
        List<Part> parts = new ArrayList<>();
        if (in.days() > 0) {
            parts.add(new Part("Sleep window kept", 1 - Math.min(1, (double) in.lateNights() / in.days()), 0.4));
            parts.add(new Part("Rest time", Math.min(1, (double) in.restDays() / in.days()), 0.3));
        }
        if (in.habitTarget() > 0) {
            parts.add(new Part("Habits", Math.min(1, (double) in.habitDone() / in.habitTarget()), 0.3));
        }
        return score(Dimension.WELLBEING, parts);
    }

    private static DimensionScore score(Dimension d, List<Part> parts) {
        double w = parts.stream().mapToDouble(Part::weight).sum();
        Integer score = w == 0 ? null
                : (int) Math.round(100 * parts.stream().mapToDouble(p -> p.value() * p.weight()).sum() / w);
        return new DimensionScore(d, score, parts.stream()
                .map(p -> new Part(p.name(), Math.round(p.value() * 100) / 100.0, p.weight())).toList());
    }

    /** Weighted score; weights in percent. Null when no dimension has data. */
    public static Integer weighted(Map<Dimension, Integer> scores, Map<Dimension, Integer> weights) {
        double w = 0;
        double sum = 0;
        for (Map.Entry<Dimension, Integer> e : scores.entrySet()) {
            int weight = weights.getOrDefault(e.getKey(), 0);
            if (e.getValue() != null && weight > 0) {
                w += weight;
                sum += weight * e.getValue();
            }
        }
        return w == 0 ? null : (int) Math.round(sum / w);
    }

    /** The weakest dimension with data and one practical suggestion with its reason (E26-05). */
    public static Suggestion weakest(Map<Dimension, DimensionScore> dims, WeekInputs in, Map<Dimension, Integer> weights) {
        DimensionScore low = dims.values().stream()
                .filter(d -> d.score() != null && weights.getOrDefault(d.dimension(), 0) > 0)
                .min(Comparator.comparingInt(DimensionScore::score)).orElse(null);
        if (low == null) {
            return null;
        }
        return switch (low.dimension()) {
            case FINANCIAL -> financialTip(low, in);
            case PRODUCTIVITY -> new Suggestion(low.dimension(), low.score(),
                    "Finish tasks before they are due",
                    (in.tasksDue() - in.tasksOnTime()) + " of " + in.tasksDue() + " things due this week were late or are not done"
                            + (in.lateTasks().isEmpty() ? "." : ": " + String.join(", ", in.lateTasks()) + "."),
                    "Split the next big task into small steps and give the first step a time today.", "/workload");
            case LEARNING -> learningTip(low, in);
            case WELLBEING -> wellbeingTip(low, in);
        };
    }

    private static Suggestion financialTip(DimensionScore d, WeekInputs in) {
        WeekInputs.BudgetUse worst = in.budgets().stream().filter(b -> b.spent() > b.limit())
                .max(Comparator.comparingDouble(b -> b.spent() - b.limit())).orElse(null);
        if (worst != null) {
            return new Suggestion(d.dimension(), d.score(), "Bring " + worst.name() + " back within budget",
                    String.format(Locale.ROOT, "You spent Rs. %,.0f on %s against a limit of Rs. %,.0f.",
                            worst.spent(), worst.name(), worst.limit()),
                    "Set a daily amount for " + worst.name() + " for the rest of the week and check it each evening.",
                    "/budgets");
        }
        WeekInputs.GoalPace behind = in.goals().stream().filter(g -> g.expected() > g.saved())
                .max(Comparator.comparingDouble(g -> g.expected() - g.saved())).orElse(null);
        String reason = behind == null ? "Your budgets and savings are close to their limits."
                : String.format(Locale.ROOT, "%s is Rs. %,.0f behind its plan.", behind.name(), behind.expected() - behind.saved());
        return new Suggestion(d.dimension(), d.score(), "Catch up on savings", reason,
                "Move a small amount to the goal right after your next income.", "/savings");
    }

    private static Suggestion learningTip(DimensionScore d, WeekInputs in) {
        if (in.plannedStudyMinutes() > 0 && in.studiedMinutes() < in.plannedStudyMinutes()) {
            return new Suggestion(d.dimension(), d.score(), "Study the time you planned",
                    String.format(Locale.ROOT, "You studied %.1f h of the %.1f h you planned.", in.studiedMinutes() / 60.0,
                            in.plannedStudyMinutes() / 60.0),
                    "Use shorter blocks: let the study planner put 45-minute sessions into your free time.", "/planner");
        }
        return new Suggestion(d.dimension(), d.score(), "Practise with a quiz",
                in.quizAverage() == null ? "You did not take a quiz this week."
                        : String.format(Locale.ROOT, "Your quiz average was %.0f%%.", in.quizAverage()),
                "Take a short quiz on your weakest topic and review the flashcards it creates.", "/quizzes");
    }

    private static Suggestion wellbeingTip(DimensionScore d, WeekInputs in) {
        if (in.lateNights() > 0) {
            String days = String.join(", ", in.lateNightDates().stream()
                    .map(x -> x.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)).toList());
            return new Suggestion(d.dimension(), d.score(), "Protect your sleep window",
                    "You were busy after bedtime on " + in.lateNights() + (in.lateNights() == 1 ? " night" : " nights")
                            + " (" + days + ").",
                    "Finish study and screens 30 minutes before bedtime; move late work to the morning.", "/calendar");
        }
        if (in.restDays() < in.days()) {
            return new Suggestion(d.dimension(), d.score(), "Keep some free time every day",
                    (in.days() - in.restDays()) + " of " + in.days() + " days had less than two free hours.",
                    "Block one free hour in your calendar on your busiest day.", "/calendar");
        }
        return new Suggestion(d.dimension(), d.score(), "Keep up your habits",
                "You checked in " + in.habitDone() + " of " + in.habitTarget() + " habit days.",
                "Pick one habit and tie it to something you already do every day.", "/habits");
    }

    /** Short labels for the radar chart. */
    public static Map<Dimension, String> labels() {
        Map<Dimension, String> m = new LinkedHashMap<>();
        for (Dimension d : Dimension.values()) {
            m.put(d, d.label());
        }
        return m;
    }
}
