package com.dayora.finance.savings.service;

import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.storage.StorageService;
import com.dayora.common.time.AppClock;
import com.dayora.finance.savings.domain.GoalContribution;
import com.dayora.finance.savings.domain.SavingsGoal;
import com.dayora.finance.savings.repository.GoalContributionRepository;
import com.dayora.finance.savings.repository.SavingsGoalRepository;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Savings goals, contributions / withdrawals and on-track status (E05-01 .. E05-03). */
@Service
public class SavingsService {

    private final SavingsGoalRepository goals;
    private final GoalContributionRepository contributions;
    private final StorageService storage;
    private final AppClock clock;

    public SavingsService(SavingsGoalRepository goals, GoalContributionRepository contributions,
                          StorageService storage, AppClock clock) {
        this.goals = goals;
        this.contributions = contributions;
        this.storage = storage;
        this.clock = clock;
    }

    // ---------- DTOs ----------

    public record GoalRequest(
            @NotBlank @Size(max = 80) String name,
            @NotNull @DecimalMin(value = "1.00") @Digits(integer = 12, fraction = 2) BigDecimal targetAmount,
            @NotNull LocalDate deadline) {
    }

    public record ContributionRequest(
            @NotNull Kind kind,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @Size(max = 200) String note,
            LocalDate date) {

        public enum Kind { CONTRIBUTE, WITHDRAW }
    }

    public record ImageUploadRequest(@NotBlank String fileName, @NotBlank String contentType, @Positive long size) {
    }

    public record ImageAttachRequest(@NotBlank String key) {
    }

    public record GoalDto(UUID id, String name, BigDecimal targetAmount, LocalDate startDate, LocalDate deadline,
                          BigDecimal saved, BigDecimal remaining, BigDecimal percent, int monthsLeft,
                          BigDecimal requiredPerMonth, BigDecimal expectedByNow, GoalMath.Status status,
                          String imageUrl, Instant achievedAt) {
    }

    public record ContributionDto(UUID id, BigDecimal amount, String note, LocalDate date, Instant createdAt) {
    }

    // ---------- operations ----------

    @Transactional(readOnly = true)
    public List<GoalDto> list(UUID userId) {
        return goals.findByUserIdOrderByDeadlineAsc(userId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public GoalDto find(UUID userId, UUID id) {
        return toDto(get(userId, id));
    }

    @Transactional
    public GoalDto create(UUID userId, GoalRequest req) {
        requireFuture(req.deadline());
        SavingsGoal g = new SavingsGoal();
        g.setUserId(userId);
        g.setName(req.name().trim());
        g.setTargetAmount(Money.of(req.targetAmount()));
        g.setStartDate(clock.today());
        g.setDeadline(req.deadline());
        goals.save(g);
        return toDto(g);
    }

    @Transactional
    public GoalDto update(UUID userId, UUID id, GoalRequest req) {
        SavingsGoal g = get(userId, id);
        if (!req.deadline().equals(g.getDeadline())) {
            requireFuture(req.deadline());
        }
        g.setName(req.name().trim());
        g.setTargetAmount(Money.of(req.targetAmount()));
        g.setDeadline(req.deadline());
        refreshAchieved(g);
        return toDto(g);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        SavingsGoal g = get(userId, id);
        if (g.getImageKey() != null) {
            storage.delete(userId, g.getImageKey());
        }
        goals.delete(g);
    }

    @Transactional
    public GoalDto contribute(UUID userId, UUID id, ContributionRequest req) {
        SavingsGoal g = get(userId, id);
        BigDecimal amount = Money.of(req.amount());
        if (req.kind() == ContributionRequest.Kind.WITHDRAW) {
            BigDecimal saved = contributions.saved(g.getId());
            if (amount.compareTo(saved) > 0) {
                throw new BadRequestException("INSUFFICIENT_SAVINGS",
                        "You can withdraw at most " + Money.rs(saved) + " from this goal");
            }
            amount = amount.negate();
        }
        GoalContribution c = new GoalContribution();
        c.setUserId(userId);
        c.setGoalId(g.getId());
        c.setAmount(amount);
        c.setNote(req.note());
        c.setOccurredOn(req.date() == null ? clock.today() : req.date());
        contributions.saveAndFlush(c);
        refreshAchieved(g);
        return toDto(g);
    }

    @Transactional(readOnly = true)
    public List<ContributionDto> history(UUID userId, UUID id) {
        SavingsGoal g = get(userId, id);
        return contributions.findByGoalIdOrderByOccurredOnDescCreatedAtDesc(g.getId()).stream()
                .map(c -> new ContributionDto(c.getId(), c.getAmount(), c.getNote(), c.getOccurredOn(),
                        c.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public StorageService.PresignedUpload imageUploadUrl(UUID userId, UUID id, ImageUploadRequest req) {
        get(userId, id);
        if (!req.contentType().startsWith("image/")) {
            throw new BadRequestException("FILE_TYPE_NOT_ALLOWED", "Goal pictures must be images");
        }
        return storage.presignUpload(userId, "goals", req.fileName(), req.contentType(), req.size());
    }

    @Transactional
    public GoalDto attachImage(UUID userId, UUID id, String key) {
        SavingsGoal g = get(userId, id);
        storage.requireOwned(userId, key);
        if (g.getImageKey() != null && !g.getImageKey().equals(key)) {
            storage.delete(userId, g.getImageKey());
        }
        g.setImageKey(key);
        return toDto(g);
    }

    /** Amount currently saved in all goals - reserved later by safe-to-spend (E22). */
    @Transactional(readOnly = true)
    public BigDecimal totalSaved(UUID userId) {
        return goals.findByUserIdOrderByDeadlineAsc(userId).stream()
                .map(g -> Money.nz(contributions.saved(g.getId()))).reduce(Money.ZERO, BigDecimal::add);
    }

    private void refreshAchieved(SavingsGoal g) {
        boolean achieved = contributions.saved(g.getId()).compareTo(g.getTargetAmount()) >= 0;
        if (achieved && g.getAchievedAt() == null) {
            g.setAchievedAt(clock.now());
        } else if (!achieved) {
            g.setAchievedAt(null);
        }
    }

    private void requireFuture(LocalDate deadline) {
        if (!deadline.isAfter(clock.today())) {
            throw new BadRequestException("INVALID_DEADLINE", "The deadline must be in the future");
        }
    }

    private SavingsGoal get(UUID userId, UUID id) {
        return goals.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Savings goal"));
    }

    private GoalDto toDto(SavingsGoal g) {
        GoalMath.Progress p = GoalMath.progress(g.getTargetAmount(), contributions.saved(g.getId()),
                g.getStartDate(), g.getDeadline(), clock.today());
        String imageUrl = g.getImageKey() == null ? null : storage.presignDownload(g.getUserId(), g.getImageKey());
        return new GoalDto(g.getId(), g.getName(), g.getTargetAmount(), g.getStartDate(), g.getDeadline(),
                p.saved(), p.remaining(), p.percent(), p.monthsLeft(), p.requiredPerMonth(), p.expectedByNow(),
                p.status(), imageUrl, g.getAchievedAt());
    }
}
