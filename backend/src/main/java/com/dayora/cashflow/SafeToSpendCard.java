package com.dayora.cashflow;

import com.dayora.cashflow.CashFlowService.SafeToSpendDto;
import com.dayora.common.domain.Money;
import com.dayora.common.spi.TodaySmartSource;
import org.springframework.stereotype.Component;

import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Safe-to-spend on the Today page (E22-02, E20-05). */
@Component
class SafeToSpendCard implements TodaySmartSource {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private final CashFlowService cashFlow;

    SafeToSpendCard(CashFlowService cashFlow) {
        this.cashFlow = cashFlow;
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public List<SmartCard> cards(UUID userId) {
        SafeToSpendDto s = cashFlow.overview(userId).safeToSpend();
        if (s.balance().signum() == 0 && s.fixedPayments().signum() == 0) {
            return List.of();
        }
        // rounded down, so the shown limit is never too high
        String value = Money.rs(s.perDay().setScale(0, RoundingMode.DOWN)) + " a day";
        return List.of(new SmartCard("safe-to-spend", "Safe to spend", value, reason(s),
                s.shortfall().signum() > 0 ? Tone.DANGER : Tone.GOOD, "/safe-to-spend"));
    }

    static String reason(SafeToSpendDto s) {
        String until = s.assumed() ? "for the next " + s.days() + " days"
                : "until " + (s.nextIncomeName() == null ? "your next income" : s.nextIncomeName()) + " on "
                + DAY.format(s.nextIncome());
        String kept = "bills (" + Money.rs(s.fixedPayments().add(s.reserved())) + "), savings ("
                + Money.rs(s.savings()) + ") and your buffer (" + Money.rs(s.buffer()) + ")";
        return s.shortfall().signum() > 0
                ? "You are " + Money.rs(s.shortfall()) + " short " + until + " after " + kept + "."
                : "What is left " + until + " after " + kept + ".";
    }
}
