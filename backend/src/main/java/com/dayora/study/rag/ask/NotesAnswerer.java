package com.dayora.study.rag.ask;

import com.dayora.ai.llm.LlmGateway;
import com.dayora.ai.llm.LlmRequest;
import com.dayora.ai.llm.Untrusted;
import com.dayora.study.academic.service.AcademicService.ModuleRef;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.rag.embed.TextFeatures;
import com.dayora.study.rag.extract.Definitions;
import com.dayora.study.rag.index.ChunkStore.Hit;
import com.dayora.study.rag.index.Retriever;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * E12-07 "Ask my notes": answers a question using only chunks retrieved from the student's own materials, and
 * shows the file and page of each source. With a language model the answer is written from the sources and must
 * cite them; the model replies NOT_FOUND when they do not contain the answer. Without one, the best matching
 * sentences are quoted. When nothing relevant is retrieved the answer is "not found in your notes".
 */
@Service
public class NotesAnswerer {

    static final int TOP_K = 6;
    static final String NOT_FOUND = "NOT_FOUND";
    public static final String NOT_FOUND_TEXT = "I couldn't find this in your notes. Try other words, choose another "
            + "module, or upload the lecture that covers it.";
    private static final Pattern CITATION = Pattern.compile("\\[S(\\d+)]");

    private static final String SYSTEM = """
            You answer a university student's question using ONLY the numbered sources from their own lecture notes.
            - If the sources do not contain the answer, reply with exactly NOT_FOUND and nothing else.
            - Otherwise answer clearly in at most 150 words, in plain language, and cite the sources you used in
              square brackets after the sentence they support, like [S1] or [S2][S3].
            - Do not add facts that are not in the sources, even if you know them.
            """ + Untrusted.RULE;

    public enum Mode { AI, EXTRACTIVE, NONE }

    public record AskRequest(@NotBlank @Size(max = 500) String question, UUID moduleId) {
    }

    public record Source(String label, UUID materialId, String title, String moduleCode, int pageFrom, int pageTo,
                         String snippet, double similarity, boolean cited) {
    }

    public record Answer(boolean found, String answer, Mode mode, List<Source> sources) {
    }

    public record SearchHit(UUID chunkId, UUID materialId, String title, String moduleCode, int pageFrom, int pageTo,
                            String snippet, double similarity) {
    }

    private final Retriever retriever;
    private final LlmGateway llm;
    private final AcademicService academic;

    public NotesAnswerer(Retriever retriever, LlmGateway llm, AcademicService academic) {
        this.retriever = retriever;
        this.llm = llm;
        this.academic = academic;
    }

    public Answer ask(UUID userId, AskRequest req) {
        if (req.moduleId() != null) {
            academic.requireModule(userId, req.moduleId());
        }
        Map<UUID, ModuleRef> modules = academic.moduleRefs(userId);
        List<Hit> hits = retriever.search(userId, req.question(), req.moduleId(), null, TOP_K);
        if (hits.isEmpty()) {
            return new Answer(false, NOT_FOUND_TEXT, Mode.NONE, List.of());
        }
        if (llm.enabled()) {
            StringBuilder user = new StringBuilder("Question: ").append(req.question().strip()).append("\n\nSources:\n");
            for (int i = 0; i < hits.size(); i++) {
                Hit h = hits.get(i);
                user.append(Untrusted.source("S" + (i + 1), h.materialTitle(), String.valueOf(h.pageFrom()), h.content()));
            }
            var reply = llm.complete(userId, LlmRequest.large("ask-notes", SYSTEM, user.toString(), 600));
            if (reply.isPresent()) {
                String text = reply.get().strip();
                if (text.isEmpty() || text.startsWith(NOT_FOUND) || text.equals(NOT_FOUND + ".")) {
                    return new Answer(false, NOT_FOUND_TEXT, Mode.AI, List.of());
                }
                Set<Integer> cited = new HashSet<>();
                Matcher m = CITATION.matcher(text);
                while (m.find()) {
                    cited.add(m.group(1).length() > 2 ? 0 : Integer.parseInt(m.group(1)));
                }
                if (cited.isEmpty() || cited.stream().anyMatch(n -> n < 1 || n > hits.size())) {
                    // an answer that cites nothing, or a source that does not exist, is not grounded: quote the notes
                    return extractive(req.question(), hits, modules);
                }
                List<Source> sources = new ArrayList<>();
                for (int i = 0; i < hits.size(); i++) {
                    sources.add(source("S" + (i + 1), hits.get(i), modules, cited.contains(i + 1)));
                }
                sources.sort(Comparator.comparing((Source s) -> !s.cited()));
                return new Answer(true, text, Mode.AI, sources);
            }
        }
        return extractive(req.question(), hits, modules);
    }

    /** The two or three sentences of the retrieved chunks that share most words with the question. */
    static Answer extractive(String question, List<Hit> hits, Map<UUID, ModuleRef> modules) {
        Set<String> q = new HashSet<>(TextFeatures.stems(question));
        record Scored(String sentence, int hit, double score) {
        }
        List<Scored> scored = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            Hit h = hits.get(i);
            for (String s : Definitions.sentences(h.content())) {
                List<String> stems = TextFeatures.stems(s);
                if (stems.isEmpty()) {
                    continue;
                }
                long overlap = new HashSet<>(stems).stream().filter(q::contains).count();
                if (overlap == 0) {
                    continue;
                }
                double score = overlap / Math.sqrt(stems.size()) + h.similarity()
                        + (Definitions.parse(s) != null ? 0.3 : 0);
                scored.add(new Scored(s, i, score));
            }
        }
        if (scored.isEmpty()) {
            return new Answer(false, NOT_FOUND_TEXT, Mode.NONE, List.of());
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed());
        LinkedHashSet<String> picked = new LinkedHashSet<>();
        Set<Integer> cited = new HashSet<>();
        StringBuilder answer = new StringBuilder();
        for (Scored s : scored) {
            if (picked.size() >= 3 || !picked.add(s.sentence())) {
                continue;
            }
            cited.add(s.hit() + 1);
            if (!answer.isEmpty()) {
                answer.append(' ');
            }
            String sentence = s.sentence().strip();
            answer.append(sentence).append(sentence.matches(".*[.!?]$") ? "" : ".").append(" [S").append(s.hit() + 1)
                    .append(']');
        }
        List<Source> sources = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            sources.add(source("S" + (i + 1), hits.get(i), modules, cited.contains(i + 1)));
        }
        sources.sort(Comparator.comparing((Source s) -> !s.cited()));
        return new Answer(true, answer.toString(), Mode.EXTRACTIVE, sources);
    }

    /** Plain similarity search over the notes (E12-03). */
    public List<SearchHit> search(UUID userId, String query, UUID moduleId, int limit) {
        if (moduleId != null) {
            academic.requireModule(userId, moduleId);
        }
        Map<UUID, ModuleRef> modules = academic.moduleRefs(userId);
        return retriever.search(userId, query, moduleId, null, Math.max(1, Math.min(limit, 20))).stream()
                .map(h -> new SearchHit(h.chunkId(), h.materialId(), h.materialTitle(), code(modules, h.moduleId()),
                        h.pageFrom(), h.pageTo(), snippet(h.content()), round(h.similarity()))).toList();
    }

    private static Source source(String label, Hit h, Map<UUID, ModuleRef> modules, boolean cited) {
        return new Source(label, h.materialId(), h.materialTitle(), code(modules, h.moduleId()), h.pageFrom(),
                h.pageTo(), snippet(h.content()), round(h.similarity()), cited);
    }

    private static String code(Map<UUID, ModuleRef> modules, UUID moduleId) {
        ModuleRef m = modules.get(moduleId);
        return m == null ? null : m.code();
    }

    static String snippet(String content) {
        String s = content.replaceAll("\\s+", " ").strip();
        return s.length() <= 280 ? s : s.substring(0, 279).strip() + "\u2026";
    }

    private static double round(double v) {
        return Math.round(v * 1000) / 1000.0;
    }
}
