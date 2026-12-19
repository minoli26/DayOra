package com.dayora.analytics.source;

import com.dayora.analytics.math.Expense;
import com.dayora.analytics.math.Outliers;
import com.dayora.analytics.math.TimePatterns;
import com.dayora.analytics.math.WeeklyTrend;
import com.dayora.insight.RuleFixtures;
import com.dayora.insight.domain.InsightRule;
import com.dayora.insight.rule.FactSource.Fact;
import com.dayora.insight.rule.RuleEvaluator;
import com.dayora.insight.rule.RuleEvaluator.Match;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The analyses with the real rules of V26 and facts built by the real fact sources (E23-01 .. E23-04). */
class AnalyticsRulesTest {

    private static final Map<String, InsightRule> RULES = RuleFixtures.load("V26__anomaly_detection.sql");
    /** A Monday. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final UUID WALLET = UUID.randomUUID();

    private static Expense expense(String category, String label, double amount, LocalDateTime at) {
        UUID id = UUID.nameUUIDFromBytes(category.getBytes());
        return new Expense(UUID.randomUUID(), BigDecimal.valueOf(amount).setScale(2), at, label, id, category, id,
                category, WALLET);
    }

    private static List<Match> check(String code, List<Fact> facts) {
        return facts.stream().map(f -> RuleEvaluator.evaluate(RULES.get(code), f).orElse(null))
                .filter(Objects::nonNull).toList();
    }

    private static List<Match> unusual(List<Expense> list) {
        return check("UNUSUAL_EXPENSE", UnusualExpenseFacts.facts(list, TODAY, RuleEvaluator.params(RULES.get("UNUSUAL_EXPENSE"))));
    }

    // ---------- E23-01 ----------

    private static List<Expense> lunches(int count) {
        List<Expense> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(expense("Lunch", "Canteen", 280 + i % 5 * 30, TODAY.minusDays(10 + i).atTime(12, 30)));
        }
        return out;
    }

    @Test
    void aTenfoldLunchIsFlaggedWithThePricesItIsComparedTo() {
        List<Expense> list = lunches(20);
        list.add(expense("Lunch", "Canteen", 3400, TODAY.minusDays(1).atTime(12, 30)));
        assertThat(unusual(list)).singleElement().satisfies(m -> {
            assertThat(m.title()).isEqualTo("Is Rs. 3,400 for Canteen right?");
            assertThat(m.message()).startsWith("You normally pay about Rs. 340 for Lunch.");
            assertThat(m.reason()).contains("your 20 other expenses");
        });
    }

    @Test
    void normalSmallOldAndUnknownExpensesAreNotFlagged() {
        List<Expense> list = lunches(20);
        list.add(expense("Lunch", "Canteen", 420, TODAY.atTime(12, 30)));
        assertThat(unusual(list)).isEmpty();
        // ten times the usual bus fare, but still below the minimum amount
        for (int i = 0; i < 20; i++) {
            list.add(expense("Bus", "Bus", 45, TODAY.minusDays(i + 8).atTime(8, 0)));
        }
        list.add(expense("Bus", "Bus", 450, TODAY.atTime(8, 0)));
        // long ago
        list.add(expense("Lunch", "Canteen", 3400, TODAY.minusDays(8).atTime(12, 30)));
        // a category without enough history
        list.add(expense("Travel", "Train", 9000, TODAY.atTime(6, 0)));
        assertThat(unusual(list)).isEmpty();
    }

    @Test
    void equalPricesNeedAClearJump() {
        List<Double> same = java.util.Collections.nCopies(10, 1000.0);
        assertThat(Outliers.score(1200, same, 1.5).zScore()).isEqualTo(2);
        assertThat(Outliers.score(1400, same, 1.5).zScore()).isEqualTo(4);
    }

    // ---------- E23-02 ----------

    /** One expense a week, the last one in the week that ended yesterday. */
    private static List<Expense> weekly(double... amounts) {
        List<Expense> out = new ArrayList<>();
        for (int i = 0; i < amounts.length; i++) {
            out.add(expense("Food", "", amounts[i], TODAY.minusDays(7L * (amounts.length - i)).atTime(13, 0)));
        }
        return out;
    }

    @Test
    void threeRisingWeeksSuggestTheEarlierAverage() {
        List<Fact> facts = TrendFacts.facts(weekly(2100, 1900, 2000, 2500, 3200), TODAY, 6);
        assertThat(check("SPENDING_TREND", facts)).singleElement().satisfies(m -> {
            assertThat(m.title()).isEqualTo("Food spending is rising every week");
            // average of the four earlier weeks is 2,125
            assertThat(m.message()).isEqualTo("It went from Rs. 1,900 to Rs. 3,200 a week, 68% more. "
                    + "A weekly budget of Rs. 2,150 brings it back to normal.");
            assertThat(m.reason()).contains("Rs. 1,900, then Rs. 2,000, then Rs. 2,500, then Rs. 3,200");
        });
        assertThat((List<?>) facts.get(0).values().get("weeks")).hasSize(5);
    }

    @Test
    void twoWeeksSmallRisesAndDropsAreNoTrend() {
        assertThat(check("SPENDING_TREND", TrendFacts.facts(weekly(3000, 2000, 3000), TODAY, 6))).isEmpty();
        assertThat(check("SPENDING_TREND", TrendFacts.facts(weekly(2000, 2100, 2210), TODAY, 6))).isEmpty();
        assertThat(TrendFacts.facts(weekly(2000, 3000, 2900), TODAY, 6)).isEmpty();
        assertThat(TrendFacts.facts(weekly(0, 0, 900), TODAY, 6)).isEmpty();
    }

    @Test
    void aHalfRecordedFirstWeekDoesNotCount() {
        List<Expense> list = weekly(2000, 2500);
        list.add(expense("Food", "", 300, TODAY.minusDays(17).atTime(13, 0)));
        assertThat(WeeklyTrend.weeks(list, TODAY.minusDays(1), 6, TODAY.minusDays(17))).hasSize(2);
    }

    // ---------- E23-03 ----------

    @Test
    void lateRidesOnWeekdaysAreAPattern() {
        List<Expense> list = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            LocalDate day = TODAY.minusDays(i);
            list.add(expense("Lunch", "", 300, day.atTime(12, 30)));
            list.add(expense("Shopping", "", 300, day.atTime(9 + i % 12, 0)));
            if (day.getDayOfWeek().getValue() <= 5 && i % 3 != 0) {
                // after midnight still counts as the night before
                list.add(expense("Ride-hailing", "", 700, i % 2 == 0 ? day.atTime(22, 0) : day.plusDays(1).atTime(0, 30)));
            }
        }
        list.add(expense("Ride-hailing", "", 700, TODAY.minusDays(3).atTime(10, 0)));
        assertThat(check("TIME_PATTERN", TimePatternFacts.facts(list, 90, 0.5))).singleElement().satisfies(m -> {
            assertThat(m.title()).isEqualTo("Most Ride-hailing expenses happen after 9 PM on weekdays");
            assertThat(m.message()).contains("in the last 90 days, about Rs. 700 each");
        });
    }

    @Test
    void chanceAndGeneralHabitsAreNotReported() {
        List<LocalDateTime> few = List.of(TODAY.atTime(22, 0), TODAY.minusDays(1).atTime(10, 0));
        assertThat(TimePatterns.strongest(few, List.of(), 0.5).orElseThrow().pValue()).isGreaterThan(0.01);
        // everything this user buys is bought on weekday evenings, so one category there is nothing special
        List<LocalDateTime> evenings = TODAY.minusDays(60).datesUntil(TODAY)
                .filter(d -> d.getDayOfWeek().getValue() <= 5).map(d -> d.atTime(18, 0)).toList();
        assertThat(TimePatterns.strongest(evenings.subList(0, 15), evenings, 0.5).orElseThrow().pValue())
                .isGreaterThan(0.01);
    }

    // ---------- E23-04 ----------

    private static List<Fact> subscriptions(List<Expense> list) {
        return SubscriptionFacts.facts(list, List.of(), TODAY);
    }

    @Test
    void threeMonthlyPaymentsLookLikeASubscription() {
        List<Expense> list = List.of(
                expense("Entertainment", "Netflix", 1500, LocalDate.of(2026, 10, 15).atTime(9, 0)),
                expense("Entertainment", "NETFLIX ", 1500, LocalDate.of(2026, 11, 15).atTime(9, 0)),
                expense("Entertainment", "Netflix", 1530, LocalDate.of(2026, 12, 15).atTime(9, 0)),
                expense("Entertainment", "Netflix", 300, LocalDate.of(2026, 12, 18).atTime(9, 0)));
        assertThat(check("SUBSCRIPTION", subscriptions(list))).singleElement().satisfies(m -> {
            assertThat(m.title()).isEqualTo("Netflix looks like a monthly payment");
            assertThat(m.message()).startsWith("You paid Rs. 1,530 3 months in a row.");
            assertThat(m.reason()).isEqualTo("Paid on 15 Oct, 15 Nov, 15 Dec.");
        });
        assertThat(check("SUBSCRIPTION", subscriptions(list.subList(1, 3)))).isEmpty();
    }

    @Test
    void dailyCancelledAndDifferentPaymentsAreNot() {
        List<Expense> list = new ArrayList<>();
        for (int i = 0; i < 90; i++) {
            list.add(expense("Food", "Canteen", 300, TODAY.minusDays(i).atTime(12, 0)));
        }
        for (int m = 0; m < 3; m++) {
            list.add(expense("Entertainment", "Cancelled", 900, TODAY.minusDays(60).minusMonths(m).atTime(12, 0)));
            list.add(expense("Shopping", "Market", 1000 + 400 * m, TODAY.minusMonths(m).atTime(12, 0)));
        }
        assertThat(check("SUBSCRIPTION", subscriptions(list))).isEmpty();
    }
}
