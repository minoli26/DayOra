package com.dayora.finance.smartentry.service;

import com.dayora.finance.transaction.domain.Transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * E08-01 rule-based parser for short sentences such as "lunch 450 at Perera's yesterday cash",
 * "Rs. 1,200 bus to Kandy" or "got 30k allowance on 1st". Pure and deterministic.
 */
public final class ExpenseTextParser {

    private static final Pattern AMOUNT = Pattern.compile(
            "(?i)((?<!\\p{L})(?:rs\\.?|lkr)|රු\\.?)?\\s*(\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.(\\d{1,2}))?\\s*(k|/=|/-)?(?![\\w/])");
    private static final Pattern DAY_OF_MONTH = Pattern.compile(
            "(?i)\\bon\\s+(?:the\\s+)?(\\d{1,2})(?:st|nd|rd|th)?\\b(?!\\s*[/.-]\\s*\\d)");
    private static final Pattern SLASH_DATE = Pattern.compile("\\b(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?\\b");
    private static final Pattern MERCHANT = Pattern.compile(
            "(?i)\\b(?:at|from|@)\\s+([A-Za-z0-9'&.\\- ]{2,40}?)(?=\\s+(?:for|on|yesterday|today|by|with|using|via|cash|card|\\d)|[,.]|$)");
    private static final Pattern WORD = Pattern.compile("[\\p{L}']+");

    private static final List<String> INCOME_WORDS = List.of("received", "got", "salary", "allowance", "earned",
            "income", "refund", "payment from", "paid me", "scholarship", "bonus", "tuition fee from");
    private static final Map<String, Transaction.PaymentMethod> PAYMENT = Map.ofEntries(
            Map.entry("cash", Transaction.PaymentMethod.CASH),
            Map.entry("card", Transaction.PaymentMethod.CARD),
            Map.entry("debit card", Transaction.PaymentMethod.CARD),
            Map.entry("credit card", Transaction.PaymentMethod.CARD),
            Map.entry("bank transfer", Transaction.PaymentMethod.BANK_TRANSFER),
            Map.entry("online transfer", Transaction.PaymentMethod.BANK_TRANSFER),
            Map.entry("ezcash", Transaction.PaymentMethod.EWALLET),
            Map.entry("frimi", Transaction.PaymentMethod.EWALLET),
            Map.entry("genie", Transaction.PaymentMethod.EWALLET),
            Map.entry("koko", Transaction.PaymentMethod.EWALLET),
            Map.entry("qr", Transaction.PaymentMethod.EWALLET));
    private static final List<String> FILLER = List.of("rs", "lkr", "for", "on", "the", "a", "an", "i", "paid", "spent",
            "bought", "buy", "with", "using", "via", "by", "to", "of", "my", "and", "yesterday", "today", "day", "before",
            "last", "this", "week", "k", "at", "from");

    private ExpenseTextParser() {
    }

    public static ParsedText parse(String raw, LocalDate today) {
        List<String> warnings = new ArrayList<>();
        String text = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        String lower = text.toLowerCase(Locale.ROOT);
        String rest = text;

        // Dates first, so "on 12th" or "12/11" are not read as amounts.
        LocalDate date = null;
        Matcher dm = DAY_OF_MONTH.matcher(rest);
        if (dm.find()) {
            date = dayOfMonth(Integer.parseInt(dm.group(1)), today);
            rest = cut(rest, dm);
        } else {
            Matcher sm = SLASH_DATE.matcher(rest);
            if (sm.find()) {
                date = slashDate(sm, today);
                if (date != null) {
                    rest = cut(rest, sm);
                }
            }
        }
        if (date == null) {
            date = relativeDate(lower, today);
        }
        if (date != null && date.isAfter(today)) {
            warnings.add("The date was in the future, so today was used.");
            date = today;
        }

        BigDecimal amount = null;
        // With several numbers ("2 coffees 300"), prefer one marked as money (Rs, LKR, 1.5k, 300/=), else the largest.
        Matcher am = AMOUNT.matcher(rest);
        int count = 0;
        int bestStart = -1;
        int bestEnd = -1;
        boolean bestMarked = false;
        while (am.find()) {
            BigDecimal v = new BigDecimal(am.group(2).replace(",", "") + (am.group(3) != null ? "." + am.group(3) : ""));
            if ("k".equalsIgnoreCase(am.group(4))) {
                v = v.multiply(BigDecimal.valueOf(1000));
            }
            if (v.signum() <= 0) {
                continue;
            }
            count++;
            boolean marked = am.group(1) != null || am.group(4) != null;
            if (amount == null || (marked && !bestMarked) || (marked == bestMarked && v.compareTo(amount) > 0)) {
                amount = v;
                bestMarked = marked;
                bestStart = am.start();
                bestEnd = am.end();
            }
        }
        if (amount != null) {
            amount = amount.setScale(2, RoundingMode.HALF_UP);
            rest = rest.substring(0, bestStart) + " " + rest.substring(bestEnd);
            if (count > 1) {
                warnings.add("More than one number found - check the amount.");
            }
        }

        Transaction.PaymentMethod payment = null;
        for (Map.Entry<String, Transaction.PaymentMethod> e : PAYMENT.entrySet()) {
            if (containsWord(lower, e.getKey()) && (payment == null || e.getKey().contains(" "))) {
                payment = e.getValue();
            }
        }

        String merchant = null;
        Matcher mm = MERCHANT.matcher(rest);
        if (mm.find()) {
            String m = mm.group(1).trim();
            if (!m.isEmpty() && !PAYMENT.containsKey(m.toLowerCase(Locale.ROOT))) {
                merchant = capitalise(m);
                rest = cut(rest, mm);
            }
        }

        Transaction.Type type = INCOME_WORDS.stream().anyMatch(w -> containsWord(lower, w))
                ? Transaction.Type.INCOME : Transaction.Type.EXPENSE;

        StringBuilder desc = new StringBuilder();
        Matcher wm = WORD.matcher(rest.toLowerCase(Locale.ROOT));
        while (wm.find()) {
            String w = wm.group();
            if (!FILLER.contains(w) && !PAYMENT.containsKey(w) && !isWeekday(w)) {
                desc.append(desc.isEmpty() ? "" : " ").append(w);
            }
        }
        if (amount == null) {
            warnings.add("No amount found.");
        }
        return new ParsedText(type, amount, date, merchant, payment, desc.toString(), warnings);
    }

    static LocalDate relativeDate(String lower, LocalDate today) {
        if (lower.contains("day before yesterday")) {
            return today.minusDays(2);
        }
        if (containsWord(lower, "yesterday") || containsWord(lower, "last night")) {
            return today.minusDays(1);
        }
        if (containsWord(lower, "today") || containsWord(lower, "this morning") || containsWord(lower, "tonight")) {
            return today;
        }
        for (DayOfWeek d : DayOfWeek.values()) {
            String name = d.getDisplayName(TextStyle.FULL, Locale.ENGLISH).toLowerCase(Locale.ROOT);
            if (containsWord(lower, name)) {
                // "monday" or "last monday" both mean the most recent Monday before today.
                return today.with(TemporalAdjusters.previous(d));
            }
        }
        return null;
    }

    private static LocalDate dayOfMonth(int day, LocalDate today) {
        if (day < 1 || day > 31) {
            return null;
        }
        LocalDate thisMonth = today.withDayOfMonth(Math.min(day, today.lengthOfMonth()));
        if (!thisMonth.isAfter(today)) {
            return thisMonth;
        }
        LocalDate prev = today.minusMonths(1);
        return prev.withDayOfMonth(Math.min(day, prev.lengthOfMonth()));
    }

    /** Sri Lankan order: day/month[/year]. */
    private static LocalDate slashDate(Matcher m, LocalDate today) {
        int d = Integer.parseInt(m.group(1));
        int mo = Integer.parseInt(m.group(2));
        int y = m.group(3) == null ? today.getYear() : Integer.parseInt(m.group(3));
        if (y < 100) {
            y += 2000;
        }
        if (mo < 1 || mo > 12 || d < 1 || d > 31) {
            return null;
        }
        try {
            LocalDate date = LocalDate.of(y, mo, d);
            return m.group(3) == null && date.isAfter(today) ? date.minusYears(1) : date;
        } catch (java.time.DateTimeException e) {
            return null;
        }
    }

    private static boolean isWeekday(String w) {
        for (DayOfWeek d : DayOfWeek.values()) {
            if (d.getDisplayName(TextStyle.FULL, Locale.ENGLISH).equalsIgnoreCase(w)) {
                return true;
            }
        }
        return false;
    }

    static boolean containsWord(String haystack, String phrase) {
        return Pattern.compile("(?<![\\p{L}])" + Pattern.quote(phrase) + "(?![\\p{L}])").matcher(haystack).find();
    }

    private static String cut(String s, Matcher m) {
        return (s.substring(0, m.start()) + " " + s.substring(m.end())).trim();
    }

    private static String capitalise(String s) {
        StringBuilder out = new StringBuilder();
        for (String part : s.split(" ")) {
            if (!part.isEmpty()) {
                out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return out.toString();
    }
}
