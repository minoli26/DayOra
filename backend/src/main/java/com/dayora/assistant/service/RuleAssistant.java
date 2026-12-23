package com.dayora.assistant.service;

import com.dayora.assistant.tools.UserTools;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Answers without a language model (no API key, daily limit used up, model failed): recognises the common questions
 * and calls the same tools. Always gives a correct answer for what it understands, and says what it can do otherwise.
 */
public final class RuleAssistant {

    private static final Pattern AMOUNT = Pattern.compile("(?:rs\\.?|lkr)?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)\\s*(k)?\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DAYS = Pattern.compile("(\\d{1,2})\\s*days?");

    static final String HELP = """
            I can answer these without AI:
            • "Can I afford headphones for Rs. 8,500?"
            • "How much did I spend this week?" or "… this month?"
            • "How much can I spend today?"
            • "When am I free tomorrow?"
            • "What is due this week?"
            • "Add expense Rs. 450 for lunch" or "Remind me to call the bank on Friday\"""";

    private RuleAssistant() {
    }

    public static String answer(String message, UserTools tools, LocalDate today) {
        String m = message.toLowerCase(Locale.ROOT).strip();
        BigDecimal amount = amount(m);
        if (m.matches("^(add|log|record|save)\\b.*") && m.contains("expense") || m.matches("^(i )?(spent|paid)\\b.*")) {
            if (amount == null) {
                return "How much was it? For example: \"Add expense Rs. 450 for lunch\".";
            }
            String note = after(m, " for ", " on ");
            return tools.expense(amount, note, note);
        }
        if (m.startsWith("remind me to ") || m.matches("^(add|create) (a )?(task|reminder)\\b.*")) {
            String title = m.replaceFirst("^remind me to |^(add|create) (a )?(task|reminder)( to)?:? ?", "");
            LocalDate due = m.contains("tomorrow") ? today.plusDays(1) : m.contains("today") ? today : null;
            title = title.replaceAll("\\b(tomorrow|today)\\b", "").strip();
            return tools.task(capitalise(title), due);
        }
        if (m.contains("afford") || m.matches(".*\\b(can|should) i (buy|get)\\b.*")) {
            if (amount == null) {
                return "How much does it cost? For example: \"Can I afford headphones for Rs. 8,500?\"";
            }
            return tools.checkAffordability(amount.doubleValue(), item(m));
        }
        if (m.contains("safe to spend") || m.matches(".*how much (can|could) i spend.*") || m.contains("left to spend")) {
            return tools.getSafeToSpend();
        }
        if (m.matches(".*\\b(spen[dt]|spending|expenses)\\b.*")) {
            int days = m.contains("month") ? today.getDayOfMonth() : m.contains("today") ? 1 : days(m, 7);
            return tools.getSpendingSummary(days);
        }
        if (m.contains("free") || m.contains("when can i") || m.contains("time to study")) {
            LocalDate from = m.contains("tomorrow") ? today.plusDays(1) : today;
            int days = m.contains("week") ? 7 : 1;
            return tools.findFreeTime(from.toString(), days, 60);
        }
        if (m.matches(".*\\b(due|deadlines?|exams?|assignments?|bills?)\\b.*")) {
            return tools.getUpcomingDeadlines(m.contains("month") ? 30 : m.contains("today") ? 1 : days(m, 7));
        }
        return HELP;
    }

    static BigDecimal amount(String m) {
        Matcher a = AMOUNT.matcher(m);
        BigDecimal best = null;
        while (a.find()) {
            String raw = a.group(1).replace(",", "");
            if (raw.isEmpty() || a.group(0).matches(".*\\d\\s*days?.*")) {
                continue;
            }
            BigDecimal v = new BigDecimal(raw);
            if (a.group(2) != null) {
                v = v.multiply(BigDecimal.valueOf(1000));
            }
            boolean marked = a.group(0).toLowerCase(Locale.ROOT).matches("\\s*(rs|lkr).*") || a.group(2) != null;
            if (marked || best == null) {
                best = v;
                if (marked) {
                    break;
                }
            }
        }
        return best == null || best.signum() <= 0 ? null : best;
    }

    private static int days(String m, int fallback) {
        Matcher d = DAYS.matcher(m);
        return d.find() ? Integer.parseInt(d.group(1)) : m.contains("week") ? 7 : fallback;
    }

    private static String item(String m) {
        Matcher i = Pattern.compile("(?:afford|buy|get)\\s+(?:an?\\s+|the\\s+|new\\s+)*([a-z][a-z ]{1,40}?)\\s*(?:for|at|\\?|$|rs|lkr|\\d)")
                .matcher(m);
        return i.find() ? i.group(1).strip() : null;
    }

    private static String after(String m, String... markers) {
        for (String k : markers) {
            int i = m.indexOf(k);
            if (i >= 0) {
                String s = m.substring(i + k.length()).replaceAll("[?.!]+$", "").strip();
                if (!s.isEmpty() && !s.matches("rs.*|\\d.*")) {
                    return s;
                }
            }
        }
        return null;
    }

    private static String capitalise(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
