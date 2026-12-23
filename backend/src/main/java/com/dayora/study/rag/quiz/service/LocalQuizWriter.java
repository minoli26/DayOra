package com.dayora.study.rag.quiz.service;

import com.dayora.study.rag.embed.TextFeatures;
import com.dayora.study.rag.extract.Definitions;
import com.dayora.study.rag.extract.Definitions.Definition;
import com.dayora.study.rag.index.ChunkStore.StoredChunk;
import com.dayora.study.rag.quiz.domain.Quiz.Difficulty;
import com.dayora.study.rag.quiz.domain.QuizQuestion.Kind;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * E12-04 builds questions straight from the notes when no language model is configured (or to top up an AI quiz
 * with too few valid questions). Definitions become "which term" and "what is" questions, other sentences become
 * fill-in-the-blank questions; wrong options are other terms from the same notes. The same notes and seed always
 * give the same quiz.
 */
@Component
public class LocalQuizWriter {

    record Found(Definition definition, StoredChunk chunk, int page) {
    }

    record Cloze(String sentence, String term, StoredChunk chunk, int page) {
    }

    public List<QuestionDraft> write(List<StoredChunk> chunks, int count, Difficulty difficulty, boolean shortAnswers,
                                     long seed) {
        Random random = new Random(seed);
        List<Found> defs = new ArrayList<>();
        Set<String> seenTerms = new HashSet<>();
        for (StoredChunk c : chunks) {
            for (Definition d : Definitions.find(c.content())) {
                if (seenTerms.add(d.term().toLowerCase(Locale.ROOT))) {
                    defs.add(new Found(d, c, pageOf(c, d.sentence())));
                }
            }
        }
        List<String> terms = new ArrayList<>(defs.stream().map(f -> f.definition().term()).toList());
        // frequent single words only fill up when the notes define fewer than four terms
        List<String> fillers = new ArrayList<>();
        for (String k : keywords(chunks, 12)) {
            if (terms.stream().noneMatch(t -> t.equalsIgnoreCase(k))) {
                fillers.add(k);
            }
        }
        Collections.shuffle(defs, random);

        int shortTarget = !shortAnswers ? 0 : switch (difficulty) {
            case EASY -> count / 5;
            case MEDIUM -> count / 4;
            case HARD -> Math.max(1, count * 2 / 5);
        };
        List<QuestionDraft> out = new ArrayList<>();
        int shorts = 0;
        for (Found f : defs) {
            if (out.size() >= count) {
                break;
            }
            Definition d = f.definition();
            String explanation = d.sentence();
            if (shorts < shortTarget && out.size() % 2 == 1) {
                out.add(new QuestionDraft(Kind.SHORT, "In your own words, what is " + lowerFirst(d.term()) + "?",
                        null, null, d.definition(), explanation, topic(d.term()), f.chunk(), f.page()));
                shorts++;
                continue;
            }
            List<String> others = distractors(terms, fillers, d.term(), random);
            if (others.size() < 3) {
                if (shortAnswers || difficulty == Difficulty.HARD) {
                    out.add(new QuestionDraft(Kind.SHORT, "What is " + lowerFirst(d.term()) + "?", null, null,
                            d.definition(), explanation, topic(d.term()), f.chunk(), f.page()));
                    shorts++;
                }
                continue;
            }
            boolean reverse = difficulty != Difficulty.EASY && random.nextInt(3) == 0;
            if (reverse) {
                // "What is X?" with definitions as options
                List<String> wrongDefs = new ArrayList<>();
                for (Found o : defs) {
                    if (o != f && wrongDefs.size() < 3) {
                        wrongDefs.add(o.definition().definition());
                    }
                }
                if (wrongDefs.size() == 3) {
                    out.add(mcq("Which statement best describes " + lowerFirst(d.term()) + "?", d.definition(),
                            wrongDefs, explanation, d.term(), f, random));
                    continue;
                }
            }
            out.add(mcq("Which term matches this description: \u201C" + clip(d.definition(), 300) + "\u201D?",
                    d.term(), others, explanation, d.term(), f, random));
        }
        if (out.size() < count) {
            List<String> blanks = new ArrayList<>(terms);
            blanks.addAll(fillers);
            for (Cloze c : clozes(chunks, blanks, random)) {
                if (out.size() >= count) {
                    break;
                }
                List<String> others = distractors(terms, fillers, c.term(), random);
                String prompt = "Fill in the blank: \u201C" + clip(blank(c.sentence(), c.term()), 380) + "\u201D";
                Found f = new Found(new Definition(c.term(), c.sentence(), c.sentence()), c.chunk(), c.page());
                if (others.size() >= 3) {
                    out.add(mcq(prompt, c.term(), others, c.sentence(), c.term(), f, random));
                } else if (shortAnswers) {
                    out.add(new QuestionDraft(Kind.SHORT, prompt, null, null, c.term(), c.sentence(), topic(c.term()),
                            c.chunk(), c.page()));
                }
            }
        }
        return out;
    }

    private static QuestionDraft mcq(String prompt, String correct, List<String> wrong, String explanation,
                                     String term, Found f, Random random) {
        List<String> options = new ArrayList<>(wrong.subList(0, 3));
        int at = random.nextInt(4);
        options.add(at, correct);
        return new QuestionDraft(Kind.MCQ, prompt, options.stream().map(o -> clip(o, 200)).toList(), at,
                correct, explanation, topic(term), f.chunk(), f.page());
    }

    /** Three other terms of the notes; generic frequent words are used only when there are too few terms. */
    private static List<String> distractors(List<String> terms, List<String> fillers, String correct, Random random) {
        List<String> out = pick(terms, correct, random, new HashSet<>(Set.of(correct.toLowerCase(Locale.ROOT))));
        if (out.size() < 3) {
            Set<String> seen = new HashSet<>(Set.of(correct.toLowerCase(Locale.ROOT)));
            out.forEach(o -> seen.add(o.toLowerCase(Locale.ROOT)));
            out = new ArrayList<>(out);
            out.addAll(pick(fillers, correct, random, seen));
        }
        return out.size() > 3 ? out.subList(0, 3) : out;
    }

    private static List<String> pick(List<String> pool, String correct, Random random, Set<String> seen) {
        List<String> out = new ArrayList<>();
        String c = correct.toLowerCase(Locale.ROOT);
        for (String t : pool) {
            String key = t.toLowerCase(Locale.ROOT);
            if (seen.add(key) && !key.contains(c) && !c.contains(key)) {
                out.add(t);
            }
        }
        Collections.shuffle(out, random);
        return out;
    }

    /** Sentences that contain a known term, to be asked as fill-in-the-blank. */
    private static List<Cloze> clozes(List<StoredChunk> chunks, List<String> terms, Random random) {
        List<Cloze> out = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (StoredChunk c : chunks) {
            for (String sentence : Definitions.sentences(c.content())) {
                if (sentence.length() < 40 || sentence.length() > 380 || !used.add(sentence)) {
                    continue;
                }
                for (String term : terms) {
                    if (term.length() >= 3 && Pattern.compile("\\b" + Pattern.quote(term) + "\\b",
                            Pattern.CASE_INSENSITIVE).matcher(sentence).find()
                            && !sentence.toLowerCase(Locale.ROOT).startsWith(term.toLowerCase(Locale.ROOT))) {
                        out.add(new Cloze(sentence, term, c, pageOf(c, sentence)));
                        break;
                    }
                }
            }
        }
        Collections.shuffle(out, random);
        return out;
    }

    static String blank(String sentence, String term) {
        return Pattern.compile("\\b" + Pattern.quote(term) + "\\b", Pattern.CASE_INSENSITIVE).matcher(sentence)
                .replaceFirst("_____");
    }

    /** Frequent longer words of the notes, used as extra wrong options and blanks. */
    static List<String> keywords(List<StoredChunk> chunks, int limit) {
        Map<String, Integer> counts = new HashMap<>();
        Map<String, String> display = new LinkedHashMap<>();
        for (StoredChunk c : chunks) {
            for (String w : c.content().split("[^\\p{L}0-9]+")) {
                String lower = w.toLowerCase(Locale.ROOT);
                if (w.length() >= 6 && TextFeatures.stems(lower).size() == 1) {
                    counts.merge(lower, 1, Integer::sum);
                    display.putIfAbsent(lower, w);
                }
            }
        }
        return counts.entrySet().stream().filter(e -> e.getValue() >= 2)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(limit).map(e -> display.get(e.getKey())).toList();
    }

    /** The page of a chunk the sentence is on: the first page, or a later one if the chunk spans pages. */
    static int pageOf(StoredChunk c, String sentence) {
        if (c.pageFrom() == c.pageTo()) {
            return c.pageFrom();
        }
        int at = c.content().indexOf(sentence);
        if (at < 0) {
            return c.pageFrom();
        }
        double share = at / (double) Math.max(1, c.content().length());
        return c.pageFrom() + (int) Math.floor(share * (c.pageTo() - c.pageFrom() + 1));
    }

    static String topic(String term) {
        return clip(term, 60);
    }

    static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1).strip() + "\u2026";
    }

    private static String lowerFirst(String term) {
        if (term.substring(1).chars().anyMatch(Character::isUpperCase)) {
            return term; // acronyms and names: "SQL", "Boyce-Codd normal form"
        }
        return Character.toLowerCase(term.charAt(0)) + term.substring(1);
    }
}
