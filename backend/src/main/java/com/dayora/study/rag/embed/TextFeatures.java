package com.dayora.study.rag.embed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Turns text into normalised word stems: lower case, no stop words, light English suffix stripping. */
public final class TextFeatures {

    static final Set<String> STOP = Set.of("a", "an", "the", "and", "or", "but", "if", "then", "than", "so", "of",
            "to", "in", "on", "at", "by", "for", "with", "from", "into", "onto", "about", "as", "is", "are", "was",
            "were", "be", "been", "being", "am", "do", "does", "did", "done", "has", "have", "had", "having", "it",
            "its", "this", "that", "these", "those", "there", "here", "which", "who", "whom", "whose", "what",
            "when", "where", "why", "how", "can", "could", "should", "would", "will", "shall", "may", "might",
            "must", "not", "no", "yes", "all", "any", "each", "every", "some", "such", "only", "own", "same",
            "very", "also", "just", "too", "i", "you", "he", "she", "we", "they", "me", "him", "her", "us", "them",
            "my", "your", "his", "our", "their", "mine", "yours", "ours", "theirs", "one", "ones", "e", "g", "eg",
            "ie", "etc", "via", "per", "more", "most", "other", "another", "both", "between", "because", "while",
            "during", "before", "after", "above", "below", "up", "down", "out", "over", "under", "again", "further",
            "once", "use", "used", "using", "uses", "called", "known", "means", "mean", "refers", "refer", "defined",
            "define", "tell", "explain", "describe", "give", "example", "examples", "lecture", "slide", "page",
            "question", "answer", "please", "like", "many", "much", "make", "makes", "made", "way", "ways");

    private TextFeatures() {
    }

    /** Content-word stems in order of appearance. */
    public static List<String> stems(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) {
            return out;
        }
        for (String raw : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (raw.length() < 2 && !raw.matches("\\d")) {
                continue;
            }
            if (STOP.contains(raw)) {
                continue;
            }
            out.add(stem(raw));
        }
        return out;
    }

    /** A small suffix stripper; enough to match "dependency" with "dependencies" or "normalised" with "normalise". */
    static String stem(String w) {
        if (w.length() <= 3 || w.chars().allMatch(Character::isDigit)) {
            return w;
        }
        String s = w;
        if (s.endsWith("ies") && s.length() > 4) {
            s = s.substring(0, s.length() - 3) + "y";
        } else if (s.endsWith("sses")) {
            s = s.substring(0, s.length() - 2);
        } else if (s.endsWith("s") && !s.endsWith("ss") && !s.endsWith("us") && !s.endsWith("is")) {
            s = s.substring(0, s.length() - 1);
        }
        for (String suffix : new String[]{"ation", "ising", "izing", "ised", "ized", "ise", "ize", "ing", "ed",
                "ly", "ment"}) {
            if (s.endsWith(suffix) && s.length() - suffix.length() >= 4) {
                s = s.substring(0, s.length() - suffix.length());
                break;
            }
        }
        if (s.endsWith("e") && s.length() > 4) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }
}
