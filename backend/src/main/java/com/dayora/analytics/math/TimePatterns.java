package com.dayora.analytics.math;

import org.apache.commons.math3.distribution.BinomialDistribution;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * E23-03: does a category happen mostly in one time band on certain days? Counts are compared with what is expected
 * by chance, using a one-sided binomial test corrected for the number of slots tried (Bonferroni).
 */
public final class TimePatterns {

    private TimePatterns() {
    }

    public enum Band {
        MORNING(5, 12, "in the morning"), AFTERNOON(12, 17, "in the afternoon"),
        EVENING(17, 21, "in the evening"), NIGHT(21, 29, "after 9 PM");

        private final int from;
        private final int to;
        private final String text;

        Band(int from, int to, String text) {
            this.from = from;
            this.to = to;
            this.text = text;
        }
    }

    /** One band on weekdays, on weekends, or on a single day of the week. */
    public record Slot(Band band, List<DayOfWeek> days) {

        /** 1 AM on Saturday still belongs to Friday night. */
        boolean contains(LocalDateTime at) {
            LocalDateTime shifted = at.minusHours(5);
            int hour = shifted.getHour() + 5;
            return hour >= band.from && hour < band.to && days.contains(shifted.getDayOfWeek());
        }

        double shareOfWeek() {
            return (band.to - band.from) * days.size() / 168.0;
        }

        public String text() {
            String day = days.size() == 5 ? "weekdays" : days.size() == 2 ? "weekends"
                    : days.get(0).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + "s";
            return band.text + " on " + day;
        }

        public String key() {
            return band + "-" + (days.size() == 5 ? "WEEKDAY" : days.size() == 2 ? "WEEKEND" : days.get(0).name());
        }
    }

    /**
     * @param share    part of the category's expenses that fall in the slot, 0-1
     * @param expected share expected by chance, 0-1
     * @param pValue   corrected probability of seeing this by chance
     */
    public record Pattern(Slot slot, int count, int total, double share, double expected, double pValue) {
    }

    private static final List<Slot> SLOTS = slots();

    private static List<Slot> slots() {
        List<List<DayOfWeek>> days = new ArrayList<>();
        days.add(List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY));
        days.add(List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
        Stream.of(DayOfWeek.values()).map(List::of).forEach(days::add);
        return Stream.of(Band.values()).flatMap(b -> days.stream().map(d -> new Slot(b, d))).toList();
    }

    /**
     * The clearest slot that holds at least {@code minShare} of the category.
     *
     * @param others all other expenses of the user: someone who buys everything at night has no special habit
     */
    public static Optional<Pattern> strongest(List<LocalDateTime> category, List<LocalDateTime> others, double minShare) {
        int total = category.size();
        if (total == 0) {
            return Optional.empty();
        }
        return SLOTS.stream().map(slot -> {
            int count = (int) category.stream().filter(slot::contains).count();
            double usual = (others.stream().filter(slot::contains).count() + 0.5) / (others.size() + 1);
            double expected = Math.min(0.99, Math.max(slot.shareOfWeek(), others.isEmpty() ? 0 : usual));
            double p = 1 - new BinomialDistribution(null, total, expected).cumulativeProbability(count - 1);
            return new Pattern(slot, count, total, (double) count / total, expected,
                    Math.min(1, Math.max(0, p) * SLOTS.size()));
        }).filter(p -> p.share() >= minShare).min(Comparator.comparingDouble(Pattern::pValue));
    }
}
