package com.dayora.finance.smartentry.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ReceiptParserTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    @Test
    void readsMerchantDateAndGrandTotal() {
        String text = """
                KEELLS SUPER
                No 12, Galle Road
                Tel: 011 2345678
                Date: 12/12/2026 10:15
                Milk 1L          450.00
                Bread            180.00
                SUB TOTAL        630.00
                TOTAL            630.00
                CASH            1000.00
                CHANGE           370.00
                """;
        ParsedText p = ReceiptParser.parse(text, TODAY);
        assertThat(p.merchant()).isEqualTo("KEELLS SUPER");
        assertThat(p.date()).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(p.amount()).isEqualByComparingTo("630.00");
        assertThat(p.warnings()).isEmpty();
    }

    @Test
    void fallsBackToLargestAmountAndHandlesThousands() {
        String text = """
                Cafe Kopi
                2026-12-01
                Latte x2     1,250.00
                Cookie         300.00
                """;
        ParsedText p = ReceiptParser.parse(text, TODAY);
        assertThat(p.amount()).isEqualByComparingTo("1250.00");
        assertThat(p.date()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(p.warnings()).singleElement().asString().contains("largest amount");
    }

    @Test
    void emptyTextGivesNoAmount() {
        ParsedText p = ReceiptParser.parse("   ", TODAY);
        assertThat(p.hasAmount()).isFalse();
        assertThat(p.merchant()).isNull();
    }
}
