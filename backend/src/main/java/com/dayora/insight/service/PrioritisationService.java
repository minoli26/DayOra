package com.dayora.insight.service;

import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.service.WalletService;
import com.dayora.insight.rule.PriorityScore;
import com.dayora.today.service.Commitment;
import com.dayora.today.service.CommitmentCollector;
import com.dayora.today.service.PriorityMath;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** "What should I handle first?": open tasks, deadlines and bills in one ranked list with reasons (E21-10). */
@Service
public class PrioritisationService {

    private final CommitmentCollector collector;
    private final WalletService wallets;
    private final AppClock clock;

    public PrioritisationService(CommitmentCollector collector, WalletService wallets, AppClock clock) {
        this.collector = collector;
        this.wallets = wallets;
        this.clock = clock;
    }

    public record RankedDto(int rank, int score, Commitment item, boolean overdue, String reason) {
    }

    private record Scored(int score, Commitment item, boolean overdue, String reason) {
    }

    public List<RankedDto> rank(UUID userId, int days) {
        Instant now = clock.now();
        Instant until = clock.startOfDay(clock.today().plusDays(days + 1L));
        BigDecimal balance = wallets.totalBalance(userId);
        List<Scored> scored = collector.open(userId, days).stream()
                .filter(c -> c.dueAt() == null || c.dueAt().isBefore(until))
                .map(c -> {
                    Instant due = PriorityMath.effectiveDue(c.dueAt(), c.timed(), clock.zone());
                    int score = PriorityScore.score(PriorityMath.urgency(due, now), c.importance(),
                            PriorityScore.costShare(c.cost(), balance));
                    String reason = Stream.of(PriorityMath.dueText(c.dueAt(), c.timed(), now, clock.zone()),
                                    c.cost() == null ? c.importanceLabel() : PriorityScore.costText(c.cost(), balance))
                            .filter(s -> !s.isEmpty()).collect(Collectors.joining(" · "));
                    return new Scored(score, c, due != null && due.isBefore(now), reason);
                })
                .sorted(Comparator.comparingInt(Scored::score).reversed()
                        .thenComparing(s -> s.item().dueAt(), Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(s -> s.item().id())).limit(50).toList();
        return IntStream.range(0, scored.size()).mapToObj(i -> new RankedDto(i + 1, scored.get(i).score(),
                scored.get(i).item(), scored.get(i).overdue(), scored.get(i).reason())).toList();
    }
}
