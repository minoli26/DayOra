package com.dayora.insight.rule;

import com.dayora.common.domain.Money;
import com.dayora.insight.domain.Insight.Severity;
import com.dayora.insight.domain.InsightRule;
import com.dayora.insight.rule.FactSource.Fact;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.expression.MapAccessor;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.SimpleEvaluationContext;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks a rule against a fact and fills its templates (E21-02). Pure and unit-tested. Expressions run in a
 * restricted context: they can compare facts and thresholds but can't reach Java types, beans or constructors.
 */
public final class RuleEvaluator {

    private static final SpelExpressionParser PARSER = new SpelExpressionParser();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)(?:\\|(\\w+))?}");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private RuleEvaluator() {
    }

    public record Match(Severity severity, String title, String message, String reason) {
    }

    /** Empty when the condition does not hold. Throws when the rule itself is broken. */
    public static Optional<Match> evaluate(InsightRule rule, Fact fact) {
        Map<String, Object> params = params(rule);
        if (!test(rule.getCondition(), fact.values(), params)) {
            return Optional.empty();
        }
        boolean critical = rule.getCriticalWhen() != null && test(rule.getCriticalWhen(), fact.values(), params);
        return Optional.of(new Match(critical ? Severity.CRITICAL : rule.getSeverity(),
                cut(fill(rule.getTitleTemplate(), fact.values(), params), 200),
                cut(fill(rule.getMessageTemplate(), fact.values(), params), 700),
                cut(fill(rule.getReasonTemplate(), fact.values(), params), 700)));
    }

    public static Map<String, Object> params(InsightRule rule) {
        try {
            return JSON.readValue(rule.getParams(), new TypeReference<>() {
            });
        } catch (Exception ex) {
            throw new IllegalStateException("Rule " + rule.getCode() + " has invalid params", ex);
        }
    }

    static boolean test(String expression, Map<String, Object> facts, Map<String, Object> params) {
        SimpleEvaluationContext ctx = SimpleEvaluationContext.forPropertyAccessors(new MapAccessor(false)).build();
        params.forEach(ctx::setVariable);
        return Boolean.TRUE.equals(PARSER.parseExpression(expression).getValue(ctx, facts, Boolean.class));
    }

    /** Replaces {@code {name}} and {@code {name|format}}; formats are money, percent, date and days. */
    static String fill(String template, Map<String, Object> facts, Map<String, Object> params) {
        return PLACEHOLDER.matcher(template).replaceAll(m -> {
            String name = m.group(1);
            if (!facts.containsKey(name) && !params.containsKey(name)) {
                throw new IllegalStateException("Unknown fact {" + name + "}");
            }
            Object v = facts.containsKey(name) ? facts.get(name) : params.get(name);
            return Matcher.quoteReplacement(format(v, m.group(2)));
        });
    }

    private static String format(Object v, String format) {
        if (v == null) {
            return "";
        }
        if (format == null) {
            return v.toString();
        }
        return switch (format) {
            case "money" -> Money.rs(number(v));
            case "percent" -> number(v).setScale(0, RoundingMode.HALF_UP).toPlainString() + "%";
            case "date" -> DATE.format((LocalDate) v);
            case "days" -> number(v).toBigInteger() + (number(v).compareTo(BigDecimal.ONE) == 0 ? " day" : " days");
            default -> throw new IllegalStateException("Unknown format " + format);
        };
    }

    private static BigDecimal number(Object v) {
        return v instanceof BigDecimal b ? b : new BigDecimal(v.toString());
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
