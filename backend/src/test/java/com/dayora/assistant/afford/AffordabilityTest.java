package com.dayora.assistant.afford;

import com.dayora.assistant.afford.Affordability.Verdict;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AffordabilityTest {

    private static BigDecimal rs(String v) {
        return new BigDecimal(v);
    }

    @Test
    void aPurchaseThatFitsLowersTheDailyLimit() {
        // Rs. 10,000 free for 10 days = Rs. 1,000 a day; Rs. 2,000 leaves Rs. 800 a day (80%)
        var r = Affordability.check(rs("2000"), rs("10000"), 10, rs("1000"), "Laptop", rs("500"));
        assertThat(r.verdict()).isEqualTo(Verdict.YES);
        assertThat(r.newPerDay()).isEqualByComparingTo("800");
        assertThat(r.goalDelayDays()).isNull();
    }

    @Test
    void itIsTightBelowSixtyPercentOfTheDailyLimit() {
        var r = Affordability.check(rs("5000"), rs("10000"), 10, rs("1000"), null, null);
        assertThat(r.verdict()).isEqualTo(Verdict.TIGHT);
        assertThat(r.newPerDay()).isEqualByComparingTo("500");
    }

    @Test
    void moreThanIsFreeSaysNoAndHowFarTheGoalMovesBack() {
        // Rs. 3,000 short; the goal needs Rs. 400 a day: 7.5 -> 8 days later
        var r = Affordability.check(rs("13000"), rs("10000"), 10, rs("1000"), "Laptop fund", rs("400"));
        assertThat(r.verdict()).isEqualTo(Verdict.NO);
        assertThat(r.shortfall()).isEqualByComparingTo("3000");
        assertThat(r.goalName()).isEqualTo("Laptop fund");
        assertThat(r.goalDelayDays()).isEqualTo(8);
        assertThat(AffordabilityService.summary(r, "a phone")).startsWith("Not right now.")
                .contains("Rs. 3,000").contains("Laptop fund back by about 8 days");
    }

    @Test
    void aNegativeAvailableAmountCountsAsNothingFree() {
        var r = Affordability.check(rs("100"), rs("-500"), 3, rs("0"), null, null);
        assertThat(r.verdict()).isEqualTo(Verdict.NO);
        assertThat(r.shortfall()).isEqualByComparingTo("100");
        assertThatThrownBy(() -> Affordability.check(rs("0"), rs("100"), 3, rs("10"), null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
