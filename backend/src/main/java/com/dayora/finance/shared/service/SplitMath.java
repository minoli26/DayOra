package com.dayora.finance.shared.service;

import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Splitting bills and simplifying debts (E06-02, E06-03). Pure and unit-tested. */
public final class SplitMath {

    private static final BigDecimal CENT = new BigDecimal("0.01");

    private SplitMath() {
    }

    public record Debt(UUID from, UUID to, BigDecimal amount) {
    }

    /** Equal split; leftover cents go to the first members so the shares always add up exactly. */
    public static Map<UUID, BigDecimal> equal(BigDecimal total, List<UUID> members) {
        if (members.isEmpty()) {
            throw new BadRequestException("NO_PARTICIPANTS", "Choose at least one person to split with");
        }
        BigDecimal base = total.divide(BigDecimal.valueOf(members.size()), 2, RoundingMode.DOWN);
        BigDecimal leftover = total.subtract(base.multiply(BigDecimal.valueOf(members.size())));
        Map<UUID, BigDecimal> result = new LinkedHashMap<>();
        for (UUID m : members) {
            BigDecimal share = base;
            if (leftover.signum() > 0) {
                share = share.add(CENT);
                leftover = leftover.subtract(CENT);
            }
            result.put(m, Money.of(share));
        }
        return result;
    }

    /** Exact amounts; they must add up to the total. */
    public static Map<UUID, BigDecimal> byAmount(BigDecimal total, Map<UUID, BigDecimal> amounts) {
        BigDecimal sum = amounts.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(total) != 0) {
            throw new BadRequestException("SPLIT_MISMATCH",
                    "The shares add up to " + Money.rs(sum) + " but the bill is " + Money.rs(total));
        }
        Map<UUID, BigDecimal> result = new LinkedHashMap<>();
        amounts.forEach((k, v) -> result.put(k, Money.of(v)));
        return result;
    }

    /**
     * Percentages that must add up to 100. Every share is rounded down and the leftover cents go, one each, to the
     * members who lost most by the rounding, so shares add up exactly and are never negative.
     */
    public static Map<UUID, BigDecimal> byPercent(BigDecimal total, Map<UUID, BigDecimal> percents) {
        BigDecimal sum = percents.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(BigDecimal.valueOf(100)) != 0) {
            throw new BadRequestException("SPLIT_MISMATCH", "Percentages must add up to 100 (now " + sum + ")");
        }
        Map<UUID, BigDecimal> result = new LinkedHashMap<>();
        Map<UUID, BigDecimal> lost = new LinkedHashMap<>();
        BigDecimal leftover = total;
        for (var e : percents.entrySet()) {
            BigDecimal exact = total.multiply(e.getValue()).movePointLeft(2);
            BigDecimal share = exact.setScale(2, RoundingMode.DOWN);
            result.put(e.getKey(), Money.of(share));
            lost.put(e.getKey(), exact.subtract(share));
            leftover = leftover.subtract(share);
        }
        List<UUID> byLoss = new ArrayList<>(lost.keySet());
        byLoss.sort(Comparator.comparing(lost::get, Comparator.reverseOrder())); // stable: ties keep their order
        for (UUID k : byLoss) {
            if (leftover.signum() <= 0) {
                break;
            }
            result.merge(k, CENT, BigDecimal::add);
            leftover = leftover.subtract(CENT);
        }
        return result;
    }

    /**
     * Turns net balances (positive = is owed money, negative = owes money) into the smallest practical set of
     * payments by repeatedly matching the largest debtor with the largest creditor.
     */
    public static List<Debt> simplify(Map<UUID, BigDecimal> net) {
        List<Map.Entry<UUID, BigDecimal>> creditors = new ArrayList<>();
        List<Map.Entry<UUID, BigDecimal>> debtors = new ArrayList<>();
        net.forEach((user, amount) -> {
            if (amount.compareTo(CENT) >= 0) {
                creditors.add(new java.util.AbstractMap.SimpleEntry<>(user, amount));
            } else if (amount.compareTo(CENT.negate()) <= 0) {
                debtors.add(new java.util.AbstractMap.SimpleEntry<>(user, amount.negate()));
            }
        });
        Comparator<Map.Entry<UUID, BigDecimal>> largest = Map.Entry.<UUID, BigDecimal>comparingByValue().reversed();
        List<Debt> debts = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            creditors.sort(largest);
            debtors.sort(largest);
            var c = creditors.get(0);
            var d = debtors.get(0);
            BigDecimal pay = c.getValue().min(d.getValue());
            debts.add(new Debt(d.getKey(), c.getKey(), Money.of(pay)));
            c.setValue(c.getValue().subtract(pay));
            d.setValue(d.getValue().subtract(pay));
            if (c.getValue().compareTo(CENT) < 0) {
                creditors.remove(0);
            }
            if (d.getValue().compareTo(CENT) < 0) {
                debtors.remove(0);
            }
        }
        return debts;
    }
}
