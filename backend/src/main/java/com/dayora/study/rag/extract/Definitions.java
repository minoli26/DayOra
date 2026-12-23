package com.dayora.study.rag.extract;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the sentences of lecture notes that define something ("A primary key is ...", "Normalisation: ...").
 * Used when no language model is available: quiz questions and flashcards are then built from these, so they
 * still come only from the student's own notes.
 */
public final class Definitions {

    public record Definition(String term, String definition, String sentence) {
    }

    private static final Pattern VERB = Pattern.compile(
            "^(?<term>[\\p{L}0-9][\\p{L}0-9 ()/'’,-]{1,70}?)\\s+(?:is defined as|is known as|refers to|is called|"
                    + "means|is|are|describes|represents)\\s+(?<def>.{12,320})$");
    private static final Pattern COLON = Pattern.compile(
            "^(?<term>[\\p{L}0-9][\\p{L}0-9 ()/'’-]{1,60}?)\\s*(?::|\\s[–—-]\\s)\\s*(?<def>.{12,320})$");
    private static final Set<String> BAD_START = Set.of("this", "that", "it", "there", "these", "those", "they",
            "he", "she", "we", "you", "i", "here", "what", "which", "who", "why", "how", "when", "where", "if",
            "each", "every", "all", "some", "one", "another", "the following", "example", "note", "figure", "table",
            "slide", "page", "week", "lecture", "today", "also", "so", "but", "and", "or", "summary", "overview",
            "introduction", "conclusion", "remember", "tip", "key points", "aim", "aims", "objectives", "outline");
    /** Words that show the "term" is really the start of a sentence, e.g. "Collision happens when ... are". */
    private static final Set<String> NOT_IN_TERM = Set.of("when", "if", "that", "which", "where", "while", "because",
            "happens", "happen", "can", "will", "should", "must", "would", "could", "has", "have", "does", "do");

    private static final Set<String> WEAK_DEF_START = Set.of("in", "on", "at", "not", "also", "now", "then", "very",
            "usually", "often", "used", "only", "still", "being", "true", "false", "important", "shown", "given",
            "more", "less", "same", "done", "possible");

    private Definitions() {
    }

    /** Splits text into sentences; line ends without punctuation (bullets, headings) also end a sentence. */
    public static List<String> sentences(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) {
            return out;
        }
        for (String line : text.split("\n")) {
            // a heading run into its first sentence ("Hash Tables A hash table is ...") is split before the article
            for (String s : line.split("(?<=[.!?])\\s+(?=[\\p{Lu}0-9“\"(])|(?<=[\\p{L}0-9)])\\s+(?=(?:A|An|The)\\s\\p{Ll})")) {
                String t = s.strip().replaceAll("^[•▪◦·*\\-–]+\\s*", "");
                if (t.length() >= 8) {
                    out.add(t);
                }
            }
        }
        return out;
    }

    /** Definitions in reading order, one per term (the first wins). */
    public static List<Definition> find(String text) {
        Map<String, Definition> found = new LinkedHashMap<>();
        for (String sentence : sentences(text)) {
            Definition d = parse(sentence);
            if (d != null) {
                found.putIfAbsent(d.term().toLowerCase(Locale.ROOT), d);
            }
        }
        return new ArrayList<>(found.values());
    }

    public static Definition parse(String sentence) {
        String s = sentence.strip();
        for (Pattern p : new Pattern[]{COLON, VERB}) {
            Matcher m = p.matcher(s);
            if (!m.matches()) {
                continue;
            }
            if (!Character.isUpperCase(m.group("term").charAt(0)) && !Character.isDigit(m.group("term").charAt(0))) {
                continue; // a definition starts a sentence; lower case means a broken line
            }
            String term = cleanTerm(m.group("term"));
            String def = m.group("def").strip().replaceAll("[.;]+$", "").replaceFirst("^(?i)that\\s+", "");
            String first = def.split("\\s+")[0].toLowerCase(Locale.ROOT);
            if (term == null || def.split("\\s+").length < 3 || WEAK_DEF_START.contains(first)) {
                continue;
            }
            def = Character.toUpperCase(def.charAt(0)) + def.substring(1);
            return new Definition(term, def, s);
        }
        return null;
    }

    private static String cleanTerm(String raw) {
        String t = raw.strip().replaceAll("^(?i)(the|a|an)\\s+", "").replaceAll("[,]+$", "").strip();
        String[] words = t.split("\\s+");
        if (words.length == 0 || words.length > 7 || t.length() < 2) {
            return null;
        }
        for (String w : words) {
            if (NOT_IN_TERM.contains(w.toLowerCase(Locale.ROOT))) {
                return null;
            }
        }
        // a heading glued to the sentence: "Microservices and Event-Driven Architecture Microservices are ..."
        if (words.length >= 3) {
            String last = words[words.length - 1];
            for (int i = 0; i < words.length - 1; i++) {
                if (words[i].equalsIgnoreCase(last)) {
                    t = last;
                    break;
                }
            }
        }
        String lower = t.toLowerCase(Locale.ROOT);
        for (String bad : BAD_START) {
            if (lower.equals(bad) || lower.startsWith(bad + " ")) {
                return null;
            }
        }
        if (t.chars().filter(Character::isLetter).count() < 2) {
            return null;
        }
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }
}
