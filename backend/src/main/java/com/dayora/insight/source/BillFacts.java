package com.dayora.insight.source;

import com.dayora.common.domain.Money;
import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.recurring.dto.RecurringDtos.BillDto;
import com.dayora.finance.recurring.dto.RecurringDtos.UpcomingDto;
import com.dayora.finance.recurring.service.RecurringService;
import com.dayora.finance.transaction.service.WalletService;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import com.dayora.insight.service.ReservationService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Facts about unpaid bills compared with the balance that is not reserved yet (E21-05). */
@Component
public class BillFacts implements FactSource {

    private final RecurringService recurring;
    private final WalletService wallets;
    private final ReservationService reservations;

    public BillFacts(RecurringService recurring, WalletService wallets, ReservationService reservations) {
        this.recurring = recurring;
        this.wallets = wallets;
        this.reservations = reservations;
    }

    @Override
    public String name() {
        return "BILL";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.TRANSACTION, Trigger.BILL, Trigger.DAILY);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        int days = ((Number) params.getOrDefault("days", 7)).intValue();
        UpcomingDto upcoming = recurring.upcoming(userId, days);
        List<BillDto> bills = Stream.concat(upcoming.overdue().stream(), upcoming.upcoming().stream())
                .filter(b -> b.direction() == RecurringItem.Direction.EXPENSE).toList();
        if (bills.isEmpty()) {
            return List.of();
        }
        BigDecimal balance = wallets.totalBalance(userId);
        Map<UUID, BigDecimal> reserved = reservations.byBill(userId);
        return bills.stream().map(b -> new Fact(b.id().toString(), values(b, balance, reserved))).toList();
    }

    /** {@code reserved} is the money set aside for other bills; {@code free} is the balance without it. */
    static Map<String, Object> values(BillDto b, BigDecimal balance, Map<UUID, BigDecimal> reservedByBill) {
        BigDecimal reserved = reservedByBill.entrySet().stream().filter(e -> !e.getKey().equals(b.id()))
                .map(Map.Entry::getValue).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal free = balance.subtract(reserved);
        Map<String, Object> v = new HashMap<>();
        v.put("billId", b.id().toString());
        v.put("name", b.name());
        v.put("amount", b.amount());
        v.put("dueDate", b.dueDate());
        v.put("daysUntilDue", b.daysUntilDue());
        v.put("balance", balance);
        v.put("reserved", reserved);
        v.put("free", free);
        v.put("missing", Money.of(b.amount().subtract(free.max(BigDecimal.ZERO)).max(BigDecimal.ZERO)));
        v.put("reservedForThis", reservedByBill.containsKey(b.id()));
        return v;
    }
}
