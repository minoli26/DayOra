package com.dayora.insight.service;

import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.recurring.dto.RecurringDtos.BillDto;
import com.dayora.finance.recurring.dto.RecurringDtos.UpcomingDto;
import com.dayora.finance.recurring.service.RecurringService;
import com.dayora.finance.transaction.service.WalletService;
import com.dayora.insight.domain.BillReservation;
import com.dayora.insight.repository.BillReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Money set aside for bills (E21-05). A reservation stops counting as soon as its bill is paid or skipped. */
@Service
public class ReservationService {

    /** Bills are generated at most 60 days ahead. */
    private static final int HORIZON_DAYS = 60;

    private final BillReservationRepository reservations;
    private final RecurringService recurring;
    private final WalletService wallets;

    public ReservationService(BillReservationRepository reservations, RecurringService recurring,
                              WalletService wallets) {
        this.reservations = reservations;
        this.recurring = recurring;
        this.wallets = wallets;
    }

    public record ReservationDto(UUID billId, String name, LocalDate dueDate, BigDecimal billAmount,
                                 BigDecimal reserved) {
    }

    @Transactional(readOnly = true)
    public List<ReservationDto> list(UUID userId) {
        List<BillReservation> all = reservations.findByUserId(userId);
        if (all.isEmpty()) {
            return List.of();
        }
        Map<UUID, BillDto> open = openBills(userId);
        return all.stream().filter(r -> open.containsKey(r.getBillId())).map(r -> {
            BillDto b = open.get(r.getBillId());
            return new ReservationDto(b.id(), b.name(), b.dueDate(), b.amount(), r.getAmount());
        }).sorted(Comparator.comparing(ReservationDto::dueDate)).toList();
    }

    @Transactional(readOnly = true)
    public Map<UUID, BigDecimal> byBill(UUID userId) {
        return list(userId).stream().collect(Collectors.toMap(ReservationDto::billId, ReservationDto::reserved));
    }

    /** Sets aside the bill's amount, or everything that is still free when the balance does not cover it. */
    @Transactional
    public ReservationDto reserve(UUID userId, UUID billId) {
        BillDto bill = openBills(userId).get(billId);
        if (bill == null) {
            throw new NotFoundException("Open bill");
        }
        BigDecimal others = byBill(userId).entrySet().stream().filter(e -> !e.getKey().equals(billId))
                .map(Map.Entry::getValue).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal amount = Money.of(wallets.totalBalance(userId).subtract(others).min(bill.amount()));
        if (amount.signum() <= 0) {
            throw new BadRequestException("NOTHING_TO_RESERVE", "There is no free money to reserve right now.");
        }
        BillReservation r = reservations.findByUserIdAndBillId(userId, billId).orElseGet(() -> {
            BillReservation n = new BillReservation();
            n.setUserId(userId);
            n.setBillId(billId);
            return n;
        });
        r.setAmount(amount);
        reservations.save(r);
        return new ReservationDto(billId, bill.name(), bill.dueDate(), bill.amount(), amount);
    }

    @Transactional
    public void release(UUID userId, UUID billId) {
        reservations.delete(reservations.findByUserIdAndBillId(userId, billId)
                .orElseThrow(() -> new NotFoundException("Reservation")));
    }

    private Map<UUID, BillDto> openBills(UUID userId) {
        UpcomingDto u = recurring.upcoming(userId, HORIZON_DAYS);
        return Stream.concat(u.overdue().stream(), u.upcoming().stream())
                .filter(b -> b.direction() == RecurringItem.Direction.EXPENSE)
                .collect(Collectors.toMap(BillDto::id, Function.identity(), (a, b) -> a));
    }
}
