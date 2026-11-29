package com.dayora.finance.report;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** E07-03 / E07-05 / E07-06 calculations and CSV safety. */
class ReportMathTest {

    @Test
    void savingsRate() {
        assertThat(ReportService.savingsRate(new BigDecimal("45000"), new BigDecimal("37300")))
                .isEqualByComparingTo("17.1");
        assertThat(ReportService.savingsRate(BigDecimal.ZERO, new BigDecimal("100"))).isEqualByComparingTo("0");
        assertThat(ReportService.savingsRate(new BigDecimal("100"), new BigDecimal("150")))
                .isEqualByComparingTo("-50.0");
    }

    @Test
    void changePercent() {
        assertThat(ReportService.changePercent(new BigDecimal("4100"), new BigDecimal("3154")))
                .isEqualByComparingTo("30.0");
        assertThat(ReportService.changePercent(new BigDecimal("10"), BigDecimal.ZERO)).isNull();
    }

    @Test
    void csvEscapingAndFormulaGuard() {
        assertThat(ExportService.csv("tea, bun")).isEqualTo("\"tea, bun\"");
        assertThat(ExportService.csv("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(ExportService.csv("=HYPERLINK(\"x\")")).startsWith("\"'=HYPERLINK");
        assertThat(ExportService.csv("+94")).isEqualTo("'+94");
        assertThat(ExportService.csv(null)).isEmpty();
    }
}
