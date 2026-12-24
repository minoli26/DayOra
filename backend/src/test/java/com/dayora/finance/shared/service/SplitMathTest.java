package com.dayora.finance.shared.service;

import com.dayora.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** E06-02 / E06-03: splits always add up; debts are simplified. */
class SplitMathTest {

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();

    @Test
    void equalSplitDistributesLeftoverCents() {
        Map<UUID, BigDecimal> split = SplitMath.equal(new BigDecimal("1000.00"), List.of(a, b, c));
        assertThat(split.values()).extracting(BigDecimal::toPlainString).containsExactly("333.34", "333.33", "333.33");
        assertThat(split.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("1000");
    }

    @Test
    void amountSplitMustMatchTotal() {
        Map<UUID, BigDecimal> ok = new LinkedHashMap<>(Map.of(a, new BigDecimal("1200"), b, new BigDecimal("600")));
        assertThat(SplitMath.byAmount(new BigDecimal("1800"), ok)).containsEntry(a, new BigDecimal("1200.00"));
        assertThatThrownBy(() -> SplitMath.byAmount(new BigDecimal("2000"), ok))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("add up");
    }

    @Test
    void percentSplitMustTotal100AndAbsorbsRounding() {
        Map<UUID, BigDecimal> pct = new LinkedHashMap<>();
        pct.put(a, new BigDecimal("33.33"));
        pct.put(b, new BigDecimal("33.33"));
        pct.put(c, new BigDecimal("33.34"));
        Map<UUID, BigDecimal> split = SplitMath.byPercent(new BigDecimal("100.00"), pct);
        assertThat(split.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("100");
        pct.put(c, new BigDecimal("30"));
        assertThatThrownBy(() -> SplitMath.byPercent(new BigDecimal("100"), pct))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void percentSplitOfATinyAmountNeverGivesANegativeShare() {
        Map<UUID, BigDecimal> pct = new LinkedHashMap<>();
        pct.put(a, new BigDecimal("33"));
        pct.put(b, new BigDecimal("33"));
        pct.put(c, new BigDecimal("33"));
        pct.put(UUID.randomUUID(), new BigDecimal("1"));
        for (String total : List.of("0.01", "0.02", "0.05", "10.01")) {
            Map<UUID, BigDecimal> split = SplitMath.byPercent(new BigDecimal(total), pct);
            assertThat(split.values()).as(total).allMatch(v -> v.signum() >= 0);
            assertThat(split.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(total);
        }
    }

    @Test
    void somebodyWithZeroPercentPaysNothing() {
        Map<UUID, BigDecimal> pct = new LinkedHashMap<>();
        pct.put(a, BigDecimal.ZERO);
        pct.put(b, new BigDecimal("33.33"));
        pct.put(c, new BigDecimal("66.67"));
        assertThat(SplitMath.byPercent(new BigDecimal("0.10"), pct).get(a)).isEqualByComparingTo("0");
    }

    @Test
    void simplifyMatchesDebtorsWithCreditors() {
        // a paid 3000 for 3 people; b paid 600 for 3 people -> a +1800, b -400, c -1200 (+ rounding)
        Map<UUID, BigDecimal> net = new LinkedHashMap<>();
        net.put(a, new BigDecimal("1600"));
        net.put(b, new BigDecimal("-400"));
        net.put(c, new BigDecimal("-1200"));
        List<SplitMath.Debt> debts = SplitMath.simplify(net);
        assertThat(debts).containsExactlyInAnyOrder(
                new SplitMath.Debt(c, a, new BigDecimal("1200.00")),
                new SplitMath.Debt(b, a, new BigDecimal("400.00")));
    }

    @Test
    void settledGroupHasNoDebts() {
        assertThat(SplitMath.simplify(Map.of(a, BigDecimal.ZERO, b, new BigDecimal("0.001")))).isEmpty();
    }
}
