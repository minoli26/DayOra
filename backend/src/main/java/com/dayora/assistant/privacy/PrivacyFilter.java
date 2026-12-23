package com.dayora.assistant.privacy;

import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * E27-05 privacy layer: removes personal details from anything that goes to the model. The model never needs to know
 * who the user is: names, e-mail addresses, phone numbers and card or account numbers are replaced by placeholders.
 * Amounts and dates stay, because the answers are about them.
 */
public final class PrivacyFilter {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    // 13-19 digits, optionally in groups: payment cards and bank accounts
    private static final Pattern CARD = Pattern.compile("\\b(?:\\d[ -]?){12,18}\\d\\b");
    // Sri Lankan and international phone numbers: +94 77 123 4567, 0771234567
    private static final Pattern PHONE = Pattern.compile("(?<![\\w.])(?:\\+\\d{1,3}[ -]?)?0?\\d{2}[ -]?\\d{3}[ -]?\\d{4}\\b");
    private static final Pattern NIC = Pattern.compile("\\b(?:\\d{9}[VvXx]|\\d{12})\\b");

    private PrivacyFilter() {
    }

    public record Result(String text, int removed) {
    }

    /** Replaces personal details; {@code names} are the user's own names (first, last, full). */
    public static Result clean(String text, Collection<String> names) {
        if (text == null || text.isEmpty()) {
            return new Result(text == null ? "" : text, 0);
        }
        int[] count = {0};
        String s = replace(EMAIL, text, "[email]", count);
        s = replace(CARD, s, "[number]", count);
        s = replace(NIC, s, "[id]", count);
        s = replace(PHONE, s, "[phone]", count);
        for (String n : names == null ? List.<String>of() : names) {
            if (n != null && n.strip().length() >= 3) {
                s = replace(Pattern.compile("\\b" + Pattern.quote(n.strip()) + "\\b", Pattern.CASE_INSENSITIVE), s,
                        "[name]", count);
            }
        }
        return new Result(s, count[0]);
    }

    public static String clean(String text) {
        return clean(text, List.of()).text();
    }

    private static String replace(Pattern p, String s, String with, int[] count) {
        Matcher m = p.matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            count[0]++;
            m.appendReplacement(out, Matcher.quoteReplacement(with));
        }
        m.appendTail(out);
        return out.toString();
    }
}
