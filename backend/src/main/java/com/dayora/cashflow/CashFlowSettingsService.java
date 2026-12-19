package com.dayora.cashflow;

import com.dayora.common.domain.Money;
import com.dayora.common.exception.NotFoundException;
import com.dayora.finance.savings.service.SavingsService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Safety buffer, smoothing factor and which savings goals are reserved (E22-03). */
@Service
public class CashFlowSettingsService {

    private final CashFlowSettingsRepository settings;
    private final ExcludedGoalRepository excluded;
    private final SavingsService savings;
    private final ApplicationEventPublisher events;

    public CashFlowSettingsService(CashFlowSettingsRepository settings, ExcludedGoalRepository excluded,
                                   SavingsService savings, ApplicationEventPublisher events) {
        this.settings = settings;
        this.excluded = excluded;
        this.savings = savings;
        this.events = events;
    }

    /** Published after the settings change; the cached figures are then out of date. */
    public record CashFlowSettingsChanged(UUID userId) {
    }

    public record Values(BigDecimal buffer, BigDecimal smoothingFactor, Set<UUID> excludedGoals) {
    }

    public record GoalChoice(UUID id, String name, BigDecimal saved, boolean reserved) {
    }

    public record SettingsDto(BigDecimal buffer, BigDecimal smoothingFactor, List<GoalChoice> goals) {
    }

    /** @param excludedGoals ids of the goals whose money may be spent */
    public record SettingsRequest(
            @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal buffer,
            @NotNull @DecimalMin("0.05") @DecimalMax("0.95") @Digits(integer = 1, fraction = 2) BigDecimal smoothingFactor,
            @NotNull Set<@NotNull UUID> excludedGoals) {
    }

    @Transactional(readOnly = true)
    public Values values(UUID userId) {
        CashFlowSettings s = settings.findByUserId(userId).orElseGet(CashFlowSettings::new);
        return new Values(s.getBuffer(), s.getSmoothingFactor(), excluded.findByUserId(userId).stream()
                .map(ExcludedGoal::getGoalId).collect(Collectors.toSet()));
    }

    @Transactional(readOnly = true)
    public SettingsDto get(UUID userId) {
        Values v = values(userId);
        return new SettingsDto(v.buffer(), v.smoothingFactor(), savings.list(userId).stream()
                .map(g -> new GoalChoice(g.id(), g.name(), g.saved(), !v.excludedGoals().contains(g.id()))).toList());
    }

    @Transactional
    public SettingsDto save(UUID userId, SettingsRequest req) {
        Set<UUID> own = savings.list(userId).stream().map(SavingsService.GoalDto::id).collect(Collectors.toSet());
        if (!own.containsAll(req.excludedGoals())) {
            throw new NotFoundException("Savings goal");
        }
        CashFlowSettings s = settings.findByUserId(userId).orElseGet(() -> {
            CashFlowSettings n = new CashFlowSettings();
            n.setUserId(userId);
            return n;
        });
        s.setBuffer(Money.of(req.buffer()));
        s.setSmoothingFactor(req.smoothingFactor());
        settings.save(s);

        Set<UUID> add = new HashSet<>(req.excludedGoals());
        for (ExcludedGoal e : excluded.findByUserId(userId)) {
            if (!add.remove(e.getGoalId())) {
                excluded.delete(e);
            }
        }
        for (UUID goal : add) {
            ExcludedGoal e = new ExcludedGoal();
            e.setUserId(userId);
            e.setGoalId(goal);
            excluded.save(e);
        }
        excluded.flush();
        events.publishEvent(new CashFlowSettingsChanged(userId));
        return get(userId);
    }
}
