package com.dayora.finance.smartentry.service;

import com.dayora.finance.transaction.domain.Transaction;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ExpenseTextParserTest {

    /** A Monday. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    @Test
    void readsAmountMerchantRelativeDateAndPayment() {
        ParsedText p = ExpenseTextParser.parse("lunch 450 at Perera's yesterday cash", TODAY);
        assertThat(p.type()).isEqualTo(Transaction.Type.EXPENSE);
        assertThat(p.amount()).isEqualByComparingTo("450");
        assertThat(p.date()).isEqualTo(TODAY.minusDays(1));
        assertThat(p.merchant()).isEqualTo("Perera's");
        assertThat(p.paymentMethod()).isEqualTo(Transaction.PaymentMethod.CASH);
        assertThat(p.description()).isEqualTo("lunch");
        assertThat(p.warnings()).isEmpty();
    }

    @Test
    void readsRupeePrefixThousandsAndDayOfMonth() {
        ParsedText p = ExpenseTextParser.parse("Rs. 1,200 bus to Kandy on 12th by card", TODAY);
        assertThat(p.amount()).isEqualByComparingTo("1200");
        assertThat(p.date()).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(p.paymentMethod()).isEqualTo(Transaction.PaymentMethod.CARD);
        assertThat(p.description()).isEqualTo("bus kandy");
    }

    @Test
    void readsShorthandThousandsWeekdayAndEwallet() {
        ParsedText p = ExpenseTextParser.parse("pickme 1.5k last friday ezcash", TODAY);
        assertThat(p.amount()).isEqualByComparingTo(new BigDecimal("1500.00"));
        assertThat(p.date()).isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(p.paymentMethod()).isEqualTo(Transaction.PaymentMethod.EWALLET);
        assertThat(p.description()).isEqualTo("pickme");
    }

    @Test
    void slashDatesAreDayFirstAndNeverInTheFuture() {
        assertThat(ExpenseTextParser.parse("printouts 120 on 10/12", TODAY).date()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(ExpenseTextParser.parse("gift 2000 25/12", TODAY).date()).isEqualTo(LocalDate.of(2025, 12, 25));
        assertThat(ExpenseTextParser.parse("on 20th movie 900", TODAY).date()).isEqualTo(LocalDate.of(2026, 11, 20));
    }

    @Test
    void prefersMarkedOrLargestNumber() {
        ParsedText p = ExpenseTextParser.parse("2 coffees 300", TODAY);
        assertThat(p.amount()).isEqualByComparingTo("300");
        assertThat(p.warnings()).anyMatch(w -> w.contains("More than one number"));
        assertThat(ExpenseTextParser.parse("bus 138 rs 60", TODAY).amount()).isEqualByComparingTo("60");
    }

    @Test
    void detectsIncome() {
        ParsedText p = ExpenseTextParser.parse("got 30k allowance", TODAY);
        assertThat(p.type()).isEqualTo(Transaction.Type.INCOME);
        assertThat(p.amount()).isEqualByComparingTo("30000");
    }

    @Test
    void warnsWhenThereIsNoAmount() {
        ParsedText p = ExpenseTextParser.parse("coffee with friends", TODAY);
        assertThat(p.hasAmount()).isFalse();
        assertThat(p.date()).isNull();
        assertThat(p.warnings()).contains("No amount found.");
    }
}
