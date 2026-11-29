package com.dayora.finance.savings.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** E05-03: required monthly amount and on-track status. */
class GoalMathTest {

    private static final LocalDate START = LocalDate.of(2026, 9, 1);
    private static final LocalDate DEADLINE = LocalDate.of(2027, 3, 1);
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);

    @Test
    void requiredMonthlyAmountSpreadsRemainingOverMonthsLeft() {
        var p = GoalMath.progress(bd(150000), bd(60000), START, DEADLINE, TODAY);
        // 93 days left -> 4 months, remaining 90,000 -> 22,500 per month
        assertThat(p.monthsLeft()).isEqualTo(4);
        assertThat(p.requiredPerMonth()).isEqualByComparingTo("22500");
        assertThat(p.percent()).isEqualByComparingTo("40.0");
    }

    @Test
    void behindWhenBelowTheStraightLine() {
        // 88 of 181 days elapsed -> expected about 72,928
        var behind = GoalMath.progress(bd(150000), bd(60000), START, DEADLINE, TODAY);
        assertThat(behind.status()).isEqualTo(GoalMath.Status.BEHIND);
        var onTrack = GoalMath.progress(bd(150000), bd(80000), START, DEADLINE, TODAY);
        assertThat(onTrack.status()).isEqualTo(GoalMath.Status.ON_TRACK);
    }

    @Test
    void achievedAndOverdue() {
        assertThat(GoalMath.progress(bd(1000), bd(1200), START, DEADLINE, TODAY).status())
                .isEqualTo(GoalMath.Status.ACHIEVED);
        var overdue = GoalMath.progress(bd(1000), bd(900), START, DEADLINE, DEADLINE.plusDays(1));
        assertThat(overdue.status()).isEqualTo(GoalMath.Status.BEHIND);
        assertThat(overdue.monthsLeft()).isZero();
        assertThat(overdue.requiredPerMonth()).isEqualByComparingTo("100");
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v);
    }
}
