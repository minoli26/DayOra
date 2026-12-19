package com.dayora.insight.rule;

import com.dayora.insight.domain.Insight.Severity;
import com.dayora.insight.domain.InsightRule;
import com.dayora.insight.rule.FactSource.Fact;
import com.dayora.insight.service.InsightRewriter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class InsightMathTest {

    private static InsightRule rule(String condition, String message) {
        InsightRule r = new InsightRule();
        r.setCode("X");
        r.setCondition(condition);
        r.setParams("{\"limit\": 10}");
        r.setSeverity(Severity.INFO);
        r.setTitleTemplate("t");
        r.setMessageTemplate(message);
        r.setReasonTemplate("r");
        return r;
    }

    @Test
    void comparesFactsWithParametersAndFillsTemplates() {
        Fact fact = new Fact("k", Map.of("amount", new BigDecimal("10.50"), "name", "Cost $1 \\ {x}", "n", 1));
        assertThat(RuleEvaluator.evaluate(rule("amount > #limit", "{amount|money} {name} {n|days} {limit}"), fact)
                .orElseThrow().message()).isEqualTo("Rs. 11 Cost $1 \\ {x} 1 day 10");
        assertThat(RuleEvaluator.evaluate(rule("amount > 11", "x"), fact)).isEmpty();
    }

    @Test
    void brokenOrUnsafeRulesAreRejected() {
        Fact fact = new Fact("k", Map.of("amount", 1));
        assertThatThrownBy(() -> RuleEvaluator.evaluate(rule("missing > 1", "x"), fact)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> RuleEvaluator.evaluate(rule("amount == 1", "{missing}"), fact))
                .hasMessageContaining("missing");
        assertThatThrownBy(() -> RuleEvaluator.evaluate(
                rule("T(java.lang.Runtime).getRuntime() != null", "x"), fact)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> RuleEvaluator.evaluate(
                rule("amount.getClass() != null", "x"), fact)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void feedbackChangesTheRank() {
        assertThat(InsightRanking.usefulness(0, 0)).isEqualTo(1);
        assertThat(InsightRanking.usefulness(3, 0)).isCloseTo(1.6, within(1e-9));
        assertThat(InsightRanking.usefulness(0, 3)).isCloseTo(0.4, within(1e-9));
        // a warning from a rule the user likes beats a critical one they keep rejecting
        assertThat(InsightRanking.rank(Severity.WARNING, InsightRanking.usefulness(3, 0)))
                .isGreaterThan(InsightRanking.rank(Severity.CRITICAL, InsightRanking.usefulness(0, 3)));
    }

    @Test
    void priorityScoreAddsTheCost() {
        BigDecimal balance = BigDecimal.valueOf(30_000);
        BigDecimal fee = BigDecimal.valueOf(12_000);
        assertThat(PriorityScore.costShare(fee, balance)).isCloseTo(0.4, within(1e-9));
        assertThat(PriorityScore.costShare(fee, BigDecimal.ZERO)).isEqualTo(1);
        assertThat(PriorityScore.costShare(null, balance)).isZero();
        assertThat(PriorityScore.score(1, 1, 1)).isEqualTo(100);
        assertThat(PriorityScore.score(0.5, 0.6, 0.4)).isEqualTo(52);
        assertThat(PriorityScore.costText(fee, balance)).isEqualTo("Costs Rs. 12,000, 40% of your balance");
        assertThat(PriorityScore.costText(fee, BigDecimal.TEN)).isEqualTo("Costs Rs. 12,000, more than you have now");
    }

    @Test
    void theLlmMayOnlyRepeatNumbersOfTheEngine() {
        String source = "You have Rs. 1,000 left for 4 days. Keep to Rs. 250.50 a day.";
        assertThat(InsightRewriter.accept(source, "Nice going! Rs. 1000 is left for 4 days,\nso aim for Rs. 250.5 a day."))
                .contains("Nice going! Rs. 1000 is left for 4 days, so aim for Rs. 250.5 a day.");
        assertThat(InsightRewriter.accept(source, "Keep to Rs. 300 a day.")).isEmpty();
        assertThat(InsightRewriter.accept(source, " ")).isEmpty();
        assertThat(InsightRewriter.accept(source, null)).isEmpty();
        assertThat(InsightRewriter.accept(source, "a".repeat(401))).isEmpty();
    }
}
