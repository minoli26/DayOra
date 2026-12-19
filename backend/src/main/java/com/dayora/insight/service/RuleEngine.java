package com.dayora.insight.service;

import com.dayora.common.time.AppClock;
import com.dayora.insight.domain.Insight;
import com.dayora.insight.domain.Insight.Severity;
import com.dayora.insight.domain.Insight.Status;
import com.dayora.insight.domain.InsightRule;
import com.dayora.insight.domain.InsightRuleSetting;
import com.dayora.insight.repository.InsightRepository;
import com.dayora.insight.repository.InsightRuleRepository;
import com.dayora.insight.repository.InsightRuleSettingRepository;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.FactSource.Fact;
import com.dayora.insight.rule.RuleEvaluator;
import com.dayora.insight.rule.RuleEvaluator.Match;
import com.dayora.insight.rule.Trigger;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import com.dayora.notification.live.LiveUpdates;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Evaluates the rules from the database for one user and keeps the insights in step with reality (E21-02/03):
 * new situations create an insight, known ones are updated in place, and insights whose condition no longer holds
 * are resolved. One broken rule or source never stops the others.
 */
@Service
public class RuleEngine {

    private static final Logger log = LoggerFactory.getLogger(RuleEngine.class);

    private final Map<String, FactSource> sources;
    private final InsightRuleRepository rules;
    private final InsightRuleSettingRepository settings;
    private final InsightRepository insights;
    private final InsightRewriter rewriter;
    private final NotificationService notifications;
    private final LiveUpdates live;
    private final ObjectMapper json;
    private final AppClock clock;
    private final TransactionTemplate tx;
    /** Evaluations of the same user run one after another, so two events can't create the same insight twice. */
    private final Object[] locks = IntStream.range(0, 64).mapToObj(i -> new Object()).toArray();

    public RuleEngine(List<FactSource> sources, InsightRuleRepository rules, InsightRuleSettingRepository settings,
                      InsightRepository insights, InsightRewriter rewriter, NotificationService notifications,
                      LiveUpdates live, ObjectMapper json, AppClock clock, PlatformTransactionManager txManager) {
        this.sources = sources.stream().collect(Collectors.toMap(FactSource::name, Function.identity()));
        this.rules = rules;
        this.settings = settings;
        this.insights = insights;
        this.rewriter = rewriter;
        this.notifications = notifications;
        this.live = live;
        this.json = json;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    /** Checks every rule whose facts may have changed. Returns the number of new insights. Call without a transaction. */
    public int evaluate(UUID userId, Trigger trigger) {
        List<UUID> created = new ArrayList<>();
        boolean changed = false;
        synchronized (locks[Math.floorMod(userId.hashCode(), locks.length)]) {
            Set<String> off = settings.findByUserId(userId).stream().filter(s -> !s.isEnabled())
                    .map(InsightRuleSetting::getRuleCode).collect(Collectors.toSet());
            for (InsightRule rule : rules.findByEnabledTrueOrderByCode()) {
                FactSource source = sources.get(rule.getFactSource());
                // a rule can be ahead of the code that supplies its facts
                if (source == null || off.contains(rule.getCode()) || !source.triggers().contains(trigger)) {
                    continue;
                }
                try {
                    List<Fact> facts = source.facts(userId, RuleEvaluator.params(rule));
                    Map<Fact, Match> matches = new LinkedHashMap<>();
                    for (Fact f : facts) {
                        RuleEvaluator.evaluate(rule, f).ifPresent(m -> matches.put(f, m));
                    }
                    changed |= Boolean.TRUE.equals(tx.execute(t -> store(userId, rule, matches, created)));
                } catch (RuntimeException ex) {
                    log.warn("Rule {} failed for user {}: {}", rule.getCode(), userId, ex.toString());
                }
            }
        }
        if (changed) {
            live.publish(userId, "INSIGHT", null);
        }
        rewriter.rewrite(created);
        return created.size();
    }

    private boolean store(UUID userId, InsightRule rule, Map<Fact, Match> matches, List<UUID> created) {
        boolean changed = false;
        Set<String> keys = new HashSet<>();
        for (Map.Entry<Fact, Match> e : matches.entrySet()) {
            String key = rule.getCode() + ":" + e.getKey().key();
            keys.add(key);
            Optional<Insight> known = insights.findByUserIdAndDedupeKey(userId, key);
            if (known.isEmpty()) {
                Insight i = new Insight();
                i.setUserId(userId);
                i.setRuleCode(rule.getCode());
                i.setType(rule.getType());
                i.setDedupeKey(key);
                i.setActionKind(rule.getActionKind());
                i.setActionLabel(rule.getActionLabel());
                i.setActionLink(rule.getActionLink());
                apply(i, e.getKey(), e.getValue());
                created.add(insights.saveAndFlush(i).getId());
                tell(i);
                changed = true;
            } else {
                changed |= refresh(known.get(), e.getKey(), e.getValue());
            }
        }
        for (Insight i : insights.findByUserIdAndRuleCodeAndResolvedAtIsNull(userId, rule.getCode())) {
            if (!keys.contains(i.getDedupeKey())) {
                i.setResolvedAt(clock.now());
                changed = true;
            }
        }
        return changed;
    }

    /** Known situation: refresh the figures. Dismissed and handled insights stay as they are. */
    private boolean refresh(Insight i, Fact fact, Match m) {
        if (i.getStatus() == Status.DISMISSED || i.getStatus() == Status.ACTED) {
            return false;
        }
        boolean worse = m.severity().compareTo(i.getSeverity()) > 0;
        boolean back = i.getResolvedAt() != null;
        if (!back && !worse && i.getMessage().equals(m.message()) && i.getTitle().equals(m.title())
                && i.getSeverity() == m.severity()) {
            return false;
        }
        if (!i.getMessage().equals(m.message())) {
            i.setFriendlyMessage(null);
        }
        i.setResolvedAt(null);
        apply(i, fact, m);
        if (worse) {
            i.setStatus(Status.NEW);
            tell(i);
        }
        return true;
    }

    private void apply(Insight i, Fact fact, Match m) {
        i.setSeverity(m.severity());
        i.setTitle(m.title());
        i.setMessage(m.message());
        i.setReason(m.reason());
        try {
            i.setSnapshot(json.writeValueAsString(new TreeMap<>(fact.values())));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Warnings also go to the notification centre; plain information only appears in the feed. Budget insights stay in
     * the feed too: the budget alerts (E03-03) already notified about the same budget.
     */
    private void tell(Insight i) {
        if (i.getSeverity() != Severity.INFO && !"BUDGET".equals(i.getType())) {
            notifications.notify(i.getUserId(), "INSIGHT", i.getSeverity() == Severity.CRITICAL
                            ? Notification.Severity.CRITICAL : Notification.Severity.WARNING,
                    i.getTitle(), i.getMessage(), "/insights");
        }
    }
}
