package com.dayora.study.rag.quiz.service;

import com.dayora.ai.llm.LlmGateway;
import com.dayora.ai.llm.LlmJson;
import com.dayora.ai.llm.LlmRequest;
import com.dayora.study.rag.index.ChunkStore.StoredChunk;
import com.dayora.study.rag.quiz.domain.Quiz.Difficulty;
import com.dayora.study.rag.quiz.domain.QuizQuestion.Kind;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * E12-04 asks the language model for quiz questions grounded in the retrieved chunks. Each chunk is labelled S1,
 * S2... and every question must name its source label; the reply is validated against {@link QuizSchema} and only
 * valid questions are kept. Only the selected note chunks are sent, never personal data.
 */
@Component
public class AiQuizWriter {

    private static final Logger log = LoggerFactory.getLogger(AiQuizWriter.class);
    static final int MAX_SOURCES = 10;

    private static final String SYSTEM = """
            You write practice quiz questions for a university student, using ONLY the lecture-note sources given.
            Never use outside knowledge; every fact in a question, answer and explanation must be in its source.
            Reply with one JSON object and nothing else. It must match this JSON Schema:
            %s
            Rules:
            - "MCQ": exactly 4 different options, one correct, "answer_index" is its position (0-3), "answer" repeats
              the correct option. Wrong options must be plausible and come from the same notes where possible.
            - "SHORT": a question answered in one or two sentences; "answer" is a model answer.
            - "explanation": one or two sentences saying why the answer is right, from the source.
            - "topic": the concept tested, 1 to 4 words (for example "Second normal form").
            - "source": the label of the source the question comes from, e.g. "S2".
            - Difficulty EASY: recall of definitions. MEDIUM: understanding and comparison. HARD: application to a
              small scenario or reasoning across ideas.
            - Do not repeat a question, and spread questions across the sources.
            """.formatted(QuizSchema.JSON_SCHEMA);

    private final LlmGateway llm;

    public AiQuizWriter(LlmGateway llm) {
        this.llm = llm;
    }

    public boolean available() {
        return llm.enabled();
    }

    public List<QuestionDraft> write(UUID userId, List<StoredChunk> chunks, int count, Difficulty difficulty,
                                     boolean shortAnswers, String topic) {
        List<StoredChunk> sources = chunks.size() > MAX_SOURCES ? chunks.subList(0, MAX_SOURCES) : chunks;
        Map<String, StoredChunk> labels = new HashMap<>();
        StringBuilder user = new StringBuilder();
        int shorts = shortAnswers ? Math.max(1, count / 4) : 0;
        user.append("Write ").append(count).append(" questions, difficulty ").append(difficulty).append('.');
        user.append(shorts == 0 ? " Only MCQ questions." : " About " + shorts + " of them SHORT, the rest MCQ.");
        if (topic != null && !topic.isBlank()) {
            user.append(" Focus on: ").append(topic.strip()).append('.');
        }
        user.append("\n\nSources:\n");
        for (int i = 0; i < sources.size(); i++) {
            StoredChunk c = sources.get(i);
            String label = "S" + (i + 1);
            labels.put(label, c);
            user.append("\n[").append(label).append("] ").append(c.materialTitle()).append(", page ")
                    .append(c.pageFrom()).append(c.pageTo() != c.pageFrom() ? "-" + c.pageTo() : "").append('\n')
                    .append(c.content()).append('\n');
        }
        LlmRequest request = LlmRequest.large("quiz", SYSTEM, user.toString(), Math.min(8000, 400 + count * 260));
        return llm.complete(userId, request).flatMap(LlmJson::object).map(json -> parse(json, labels, shortAnswers))
                .orElse(List.of());
    }

    static List<QuestionDraft> parse(JsonNode json, Map<String, StoredChunk> labels, boolean shortAnswers) {
        List<QuestionDraft> out = new ArrayList<>();
        JsonNode questions = json.get("questions");
        if (questions == null || !questions.isArray()) {
            return out;
        }
        Set<String> prompts = new HashSet<>();
        int rejected = 0;
        for (JsonNode q : questions) {
            if (QuizSchema.violation(q, labels.keySet()).isPresent()) {
                rejected++;
                continue;
            }
            Kind kind = Kind.valueOf(q.get("type").asText().toUpperCase(Locale.ROOT));
            if (kind == Kind.SHORT && !shortAnswers) {
                continue;
            }
            String prompt = q.get("question").asText().strip();
            if (!prompts.add(prompt.toLowerCase(Locale.ROOT))) {
                continue;
            }
            StoredChunk source = labels.get(q.get("source").asText().trim());
            List<String> options = null;
            Integer index = null;
            String answer = q.get("answer").asText().strip();
            if (kind == Kind.MCQ) {
                options = new ArrayList<>();
                for (JsonNode o : q.get("options")) {
                    options.add(o.asText().strip());
                }
                index = q.get("answer_index").asInt();
                answer = options.get(index);
            }
            out.add(new QuestionDraft(kind, prompt, options, index, answer, q.get("explanation").asText().strip(),
                    q.get("topic").asText().strip(), source, source.pageFrom()));
        }
        if (rejected > 0) {
            log.info("Quiz generation: {} question(s) rejected by schema validation", rejected);
        }
        return out;
    }
}
