package com.dayora.insight.service;

import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.insight.domain.Insight;
import com.dayora.insight.domain.Insight.Severity;
import com.dayora.insight.domain.Insight.Status;
import com.dayora.insight.domain.InsightRule;
import com.dayora.insight.domain.InsightRuleSetting;
import com.dayora.insight.repository.InsightRepository;
import com.dayora.insight.repository.InsightRuleRepository;
import com.dayora.insight.repository.InsightRuleSettingRepository;
import com.dayora.insight.rule.InsightRanking;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The insights feed: ranking, filters, feedback, actions and rule switches (E21-07, E21-08). */
@Service
public class InsightService {

    private final InsightRepository insights;
    private final InsightRuleRepository rules;
    private final InsightRuleSettingRepository settings;
    private final Map<String, InsightActionHandler> handlers;
    private final ObjectMapper json;
    private final AppClock clock;

    public InsightService(InsightRepository insights, InsightRuleRepository rules,
                          InsightRuleSettingRepository settings, List<InsightActionHandler> handlers,
                          ObjectMapper json, AppClock clock) {
        this.insights = insights;
        this.rules = rules;
        this.settings = settings;
        this.handlers = handlers.stream().collect(Collectors.toMap(InsightActionHandler::kind, Function.identity()));
        this.json = json;
        this.clock = clock;
    }

    /**
     * @param message the friendly text when there is one, otherwise the template text
     * @param actionRuns true when the action does something on the server; false when it only opens a page
     */
    public record InsightDto(UUID id, String ruleCode, String type, Severity severity, String title, String message,
                             String reason, JsonNode snapshot, String actionKind, String actionLabel,
                             String actionLink, boolean actionRuns, Status status, Boolean useful, boolean resolved,
                             double rank, Instant createdAt) {
    }

    public record RuleDto(String code, String type, String name, String description, boolean enabled,
                          double usefulness) {
    }

    /** Open insights, best rank first. With {@code history} also dismissed, handled and resolved ones, newest first. */
    @Transactional(readOnly = true)
    public List<InsightDto> feed(UUID userId, String type, Severity severity, boolean history) {
        Map<String, Double> usefulness = usefulness(userId);
        List<Insight> list = history
                ? insights.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 200))
                : insights.findByUserIdAndResolvedAtIsNull(userId).stream().filter(Insight::open).toList();
        var dtos = list.stream().filter(i -> type == null || i.getType().equalsIgnoreCase(type))
                .filter(i -> severity == null || i.getSeverity() == severity)
                .map(i -> dto(i, usefulness));
        return (history ? dtos : dtos.sorted(Comparator.comparingDouble(InsightDto::rank).reversed()
                .thenComparing(InsightDto::createdAt, Comparator.reverseOrder()))).toList();
    }

    @Transactional
    public void markSeen(UUID userId) {
        insights.findByUserIdAndResolvedAtIsNull(userId).stream().filter(i -> i.getStatus() == Status.NEW)
                .forEach(i -> i.setStatus(Status.SEEN));
    }

    @Transactional
    public InsightDto dismiss(UUID userId, UUID id, boolean dismissed) {
        Insight i = get(userId, id);
        if (i.getStatus() != Status.ACTED) {
            i.setStatus(dismissed ? Status.DISMISSED : Status.SEEN);
        }
        return dto(i, usefulness(userId));
    }

    /** @param useful null takes the feedback back */
    @Transactional
    public InsightDto feedback(UUID userId, UUID id, Boolean useful) {
        Insight i = get(userId, id);
        i.setUseful(useful);
        insights.flush();
        return dto(i, usefulness(userId));
    }

    /** Runs the insight's action and marks it as handled. */
    @Transactional
    public InsightDto act(UUID userId, UUID id) {
        Insight i = get(userId, id);
        if (i.getStatus() == Status.ACTED) {
            throw new ConflictException("ALREADY_DONE", "You have already handled this insight.");
        }
        InsightActionHandler handler = i.getActionKind() == null ? null : handlers.get(i.getActionKind());
        if (handler != null) {
            handler.act(userId, i, read(i));
        }
        i.setStatus(Status.ACTED);
        return dto(i, usefulness(userId));
    }

    @Transactional(readOnly = true)
    public List<RuleDto> rules(UUID userId) {
        Map<String, Boolean> chosen = settings.findByUserId(userId).stream()
                .collect(Collectors.toMap(InsightRuleSetting::getRuleCode, InsightRuleSetting::isEnabled));
        Map<String, Double> usefulness = usefulness(userId);
        return rules.findByEnabledTrueOrderByCode().stream()
                .map(r -> rule(r, chosen.getOrDefault(r.getCode(), true), usefulness))
                .sorted(Comparator.comparing(RuleDto::type).thenComparing(RuleDto::name)).toList();
    }

    /** Switching a rule off also closes its open insights. */
    @Transactional
    public RuleDto setRule(UUID userId, String code, boolean enabled) {
        InsightRule r = rules.findById(code).filter(InsightRule::isEnabled)
                .orElseThrow(() -> new NotFoundException("Rule"));
        InsightRuleSetting s = settings.findByUserIdAndRuleCode(userId, code).orElseGet(() -> {
            InsightRuleSetting n = new InsightRuleSetting();
            n.setUserId(userId);
            n.setRuleCode(code);
            return n;
        });
        s.setEnabled(enabled);
        settings.save(s);
        if (!enabled) {
            insights.findByUserIdAndRuleCodeAndResolvedAtIsNull(userId, code)
                    .forEach(i -> i.setResolvedAt(clock.now()));
        }
        return rule(r, enabled, usefulness(userId));
    }

    private static RuleDto rule(InsightRule r, boolean enabled, Map<String, Double> usefulness) {
        return new RuleDto(r.getCode(), r.getType(), r.getName(), r.getDescription(), enabled,
                usefulness.getOrDefault(r.getCode(), 1.0));
    }

    private Map<String, Double> usefulness(UUID userId) {
        return insights.feedback(userId).stream().collect(Collectors.toMap(InsightRepository.RuleFeedback::getRuleCode,
                f -> InsightRanking.usefulness(f.getUseful(), f.getNotUseful())));
    }

    private Insight get(UUID userId, UUID id) {
        return insights.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Insight"));
    }

    private JsonNode read(Insight i) {
        try {
            return json.readTree(i.getSnapshot());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Insight " + i.getId() + " has a broken snapshot", ex);
        }
    }

    private InsightDto dto(Insight i, Map<String, Double> usefulness) {
        return new InsightDto(i.getId(), i.getRuleCode(), i.getType(), i.getSeverity(), i.getTitle(),
                i.getFriendlyMessage() == null ? i.getMessage() : i.getFriendlyMessage(), i.getReason(), read(i),
                i.getActionKind(), i.getActionLabel(), i.getActionLink(), handlers.containsKey(
                        i.getActionKind() == null ? "" : i.getActionKind()), i.getStatus(), i.getUseful(),
                i.getResolvedAt() != null,
                InsightRanking.rank(i.getSeverity(), usefulness.getOrDefault(i.getRuleCode(), 1.0)), i.getCreatedAt());
    }
}
