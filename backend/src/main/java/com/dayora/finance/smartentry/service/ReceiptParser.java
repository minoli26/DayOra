package com.dayora.finance.smartentry.service;

import com.dayora.finance.transaction.domain.Transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** E08-05: reads merchant, date and total from OCR text of a till receipt. Pure. */
public final class ReceiptParser {

    private static final Pattern MONEY = Pattern.compile("(\\d{1,3}(?:,\\d{3})+|\\d+)[.,](\\d{2})(?!\\d)");
    private static final Pattern TOTAL_LINE = Pattern.compile(
            "(?i)\\b(grand\\s*total|net\\s*total|total\\s*(?:amount|due|payable)?|amount\\s*(?:due|payable)|balance\\s*due|to\\s*pay)\\b");
    private static final Pattern SUBTOTAL = Pattern.compile("(?i)sub\\s*-?\\s*total|total\\s*items|total\\s*qty|discount|change|cash\\s*tendered|tax");
    private static final Pattern DATE_DMY = Pattern.compile("\\b(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{2,4})\\b");
    private static final Pattern DATE_YMD = Pattern.compile("\\b(20\\d{2})[/.-](\\d{1,2})[/.-](\\d{1,2})\\b");
    private static final Pattern LETTERS = Pattern.compile(".*\\p{L}{3,}.*");
    private static final Pattern NOISE = Pattern.compile("(?i)(tel|phone|vat|reg|invoice|receipt|bill\\s*no|cashier|www\\.|\\.lk|\\.com|@)");

    private ReceiptParser() {
    }

    public static ParsedText parse(String ocrText, LocalDate today) {
        List<String> warnings = new ArrayList<>();
        List<String> lines = ocrText == null ? List.of() : ocrText.lines().map(String::trim).filter(l -> !l.isEmpty()).toList();

        BigDecimal total = null;
        // Prefer the last "total" line that is not a sub-total, since grand totals come after sub-totals.
        for (String l : lines) {
            if (TOTAL_LINE.matcher(l).find() && !SUBTOTAL.matcher(l).find()) {
                BigDecimal v = lastMoney(l);
                if (v != null) {
                    total = v;
                }
            }
        }
        if (total == null) {
            BigDecimal max = null;
            for (String l : lines) {
                if (SUBTOTAL.matcher(l).find()) {
                    continue;
                }
                BigDecimal v = lastMoney(l);
                if (v != null && (max == null || v.compareTo(max) > 0)) {
                    max = v;
                }
            }
            total = max;
            if (total != null) {
                warnings.add("No total line found; the largest amount on the receipt was used.");
            }
        }
        if (total == null) {
            warnings.add("Could not read an amount from the receipt.");
        }

        LocalDate date = null;
        for (String l : lines) {
            date = date(l, today);
            if (date != null) {
                break;
            }
        }
        if (date != null && date.isAfter(today)) {
            date = null;
        }

        String merchant = null;
        for (String l : lines.subList(0, Math.min(5, lines.size()))) {
            if (LETTERS.matcher(l).matches() && !NOISE.matcher(l).find() && MONEY.matcher(l).results().findAny().isEmpty()) {
                merchant = tidy(l);
                break;
            }
        }
        String description = merchant == null ? "" : merchant.toLowerCase(Locale.ROOT);
        return new ParsedText(Transaction.Type.EXPENSE, total, date, merchant, null, description, warnings);
    }

    static BigDecimal lastMoney(String line) {
        Matcher m = MONEY.matcher(line);
        BigDecimal last = null;
        while (m.find()) {
            last = new BigDecimal(m.group(1).replace(",", "") + "." + m.group(2)).setScale(2, RoundingMode.HALF_UP);
        }
        return last != null && last.signum() > 0 ? last : null;
    }

    private static LocalDate date(String l, LocalDate today) {
        try {
            Matcher ymd = DATE_YMD.matcher(l);
            if (ymd.find()) {
                return LocalDate.of(Integer.parseInt(ymd.group(1)), Integer.parseInt(ymd.group(2)), Integer.parseInt(ymd.group(3)));
            }
            Matcher dmy = DATE_DMY.matcher(l);
            if (dmy.find()) {
                int y = Integer.parseInt(dmy.group(3));
                y = y < 100 ? y + 2000 : y;
                return LocalDate.of(y, Integer.parseInt(dmy.group(2)), Integer.parseInt(dmy.group(1)));
            }
        } catch (java.time.DateTimeException e) {
            return null;
        }
        return null;
    }

    private static String tidy(String s) {
        String t = s.replaceAll("[^\\p{L}\\p{N}&'.\\- ]", "").replaceAll("\\s+", " ").trim();
        return t.length() > 60 ? t.substring(0, 60) : t;
    }
}
