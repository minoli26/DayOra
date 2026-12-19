package com.dayora.analytics.math;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** E23-04: finds the same amount paid to the same merchant about once a month. */
public final class Subscriptions {

    private static final int MIN_GAP = 26;
    private static final int MAX_GAP = 35;
    /** Exchange rates move the price of foreign subscriptions a little. */
    private static final BigDecimal TOLERANCE = new BigDecimal("0.03");

    private Subscriptions() {
    }

    /** @param payments the monthly run, oldest first */
    public record Found(String merchant, List<Expense> payments) {

        public Expense last() {
            return payments.get(payments.size() - 1);
        }
    }

    public static List<Found> find(List<Expense> expenses, LocalDate today) {
        Map<String, List<Expense>> byMerchant = expenses.stream().filter(e -> !e.label().isBlank())
                .collect(Collectors.groupingBy(e -> normalise(e.label()), TreeMap::new, Collectors.toList()));
        List<Found> out = new ArrayList<>();
        for (List<Expense> all : byMerchant.values()) {
            List<Expense> left = new ArrayList<>(all);
            left.sort(Comparator.comparing(Expense::at));
            // one merchant can sell several subscriptions, each with its own price
            while (!left.isEmpty()) {
                Expense latest = left.get(left.size() - 1);
                List<Expense> same = left.stream().filter(e -> sameAmount(e.amount(), latest.amount())).toList();
                left.removeAll(same);
                List<Expense> run = monthlyRun(same);
                if (run.size() > 1 && ChronoUnit.DAYS.between(latest.date(), today) <= MAX_GAP) {
                    out.add(new Found(latest.label().trim(), run));
                }
            }
        }
        return out;
    }

    /** Payments that follow each other monthly, counted back from the latest. A daily coffee breaks the run at once. */
    private static List<Expense> monthlyRun(List<Expense> sorted) {
        int start = sorted.size() - 1;
        while (start > 0) {
            long gap = ChronoUnit.DAYS.between(sorted.get(start - 1).date(), sorted.get(start).date());
            if (gap < MIN_GAP || gap > MAX_GAP) {
                break;
            }
            start--;
        }
        return List.copyOf(sorted.subList(start, sorted.size()));
    }

    public static boolean sameAmount(BigDecimal a, BigDecimal b) {
        return a.subtract(b).abs().compareTo(b.multiply(TOLERANCE)) <= 0;
    }

    public static String normalise(String merchant) {
        return merchant.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
