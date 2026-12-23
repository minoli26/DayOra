package com.dayora.assistant.afford;

import com.dayora.cashflow.CashFlowService;
import com.dayora.common.domain.Money;
import com.dayora.common.time.AppClock;
import com.dayora.finance.savings.service.SavingsService;
import com.dayora.finance.savings.service.SavingsService.GoalDto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.UUID;

/** E27-04 the affordability check over the user's own safe-to-spend and savings goals. */
@Service
public class AffordabilityService {

    private final CashFlowService cashFlow;
    private final SavingsService savings;
    private final AppClock clock;

    public AffordabilityService(CashFlowService cashFlow, SavingsService savings, AppClock clock) {
        this.cashFlow = cashFlow;
        this.savings = savings;
        this.clock = clock;
    }

    public record Answer(Affordability.Result result, String summary) {
    }

    public Answer check(UUID userId, BigDecimal amount, String item) {
        var s = cashFlow.overview(userId).safeToSpend();
        GoalDto goal = savings.list(userId).stream()
                .filter(g -> g.achievedAt() == null && g.remaining() != null && g.remaining().signum() > 0
                        && g.deadline() != null)
                .min(Comparator.comparing(GoalDto::deadline)).orElse(null);
        BigDecimal goalPerDay = null;
        if (goal != null) {
            long left = Math.max(1, ChronoUnit.DAYS.between(clock.today(), goal.deadline()));
            goalPerDay = goal.remaining().divide(BigDecimal.valueOf(left), 2, RoundingMode.HALF_UP);
        }
        Affordability.Result r = Affordability.check(amount, s.available(), s.days(), s.perDay(),
                goal == null ? null : goal.name(), goalPerDay);
        return new Answer(r, summary(r, item == null || item.isBlank() ? "it" : item.strip()));
    }

    static String summary(Affordability.Result r, String item) {
        String until = r.days() == 1 ? "tomorrow" : "the next " + r.days() + " days";
        return switch (r.verdict()) {
            case YES -> "Yes, you can afford " + item + " for " + Money.rs(r.amount()) + ". Your safe-to-spend goes from "
                    + Money.rs(r.perDay()) + " to " + Money.rs(r.newPerDay()) + " a day for " + until + ".";
            case TIGHT -> "You can, but it gets tight: " + item + " for " + Money.rs(r.amount())
                    + " leaves " + Money.rs(r.newPerDay()) + " a day instead of " + Money.rs(r.perDay()) + " for "
                    + until + ". Waiting until after your next income would be safer.";
            case NO -> "Not right now. " + Money.rs(r.amount()) + " is " + Money.rs(r.shortfall())
                    + " more than you have free until your next income (" + Money.rs(r.available()) + ")."
                    + (r.goalDelayDays() == null ? " The rest would come from money set aside for bills."
                    : " Taking it from savings would push " + r.goalName() + " back by about " + r.goalDelayDays()
                    + (r.goalDelayDays() == 1 ? " day." : " days."));
        };
    }
}
