package com.dayora.study.rag.quiz.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.study.academic.service.AcademicService.ModuleRef;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.rag.index.ChunkStore.Hit;
import com.dayora.study.rag.index.ChunkStore.StoredChunk;
import com.dayora.study.rag.index.ChunkStore;
import com.dayora.study.rag.index.Retriever;
import com.dayora.study.rag.quiz.domain.Quiz.Difficulty;
import com.dayora.study.rag.quiz.domain.Quiz.GeneratedBy;
import com.dayora.study.rag.quiz.domain.Quiz;
import com.dayora.study.rag.quiz.domain.QuizAnswer.MarkedBy;
import com.dayora.study.rag.quiz.domain.QuizAnswer;
import com.dayora.study.rag.quiz.domain.QuizAttempt;
import com.dayora.study.rag.quiz.domain.QuizQuestion.Kind;
import com.dayora.study.rag.quiz.domain.QuizQuestion;
import com.dayora.study.rag.quiz.repository.QuizAnswerRepository;
import com.dayora.study.rag.quiz.repository.QuizAttemptRepository;
import com.dayora.study.rag.quiz.repository.QuizQuestionRepository;
import com.dayora.study.rag.quiz.repository.QuizRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * E12-04 to E12-06: generate quizzes from indexed lecture materials, take and grade them, keep the history, turn
 * wrong answers into flashcards and work out weak topics per module.
 */
@Service
public class QuizService {

    static final int MIN_QUESTIONS = 3;
    static final int MAX_QUESTIONS = 20;
    static final double WEAK_BELOW = 0.6;

    private final QuizRepository quizzes;
    private final QuizQuestionRepository questions;
    private final QuizAttemptRepository attempts;
    private final QuizAnswerRepository answers;
    private final AcademicService academic;
    private final ChunkStore chunks;
    private final Retriever retriever;
    private final AiQuizWriter ai;
    private final LocalQuizWriter local;
    private final ShortAnswerMarker marker;
    private final MistakeCards mistakes;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final AppClock clock;

    public QuizService(QuizRepository quizzes, QuizQuestionRepository questions, QuizAttemptRepository attempts,
                       QuizAnswerRepository answers, AcademicService academic, ChunkStore chunks, Retriever retriever,
                       AiQuizWriter ai, LocalQuizWriter local, ShortAnswerMarker marker, MistakeCards mistakes,
                       JdbcTemplate jdbc, PlatformTransactionManager tx, AppClock clock) {
        this.quizzes = quizzes;
        this.questions = questions;
        this.attempts = attempts;
        this.answers = answers;
        this.academic = academic;
        this.chunks = chunks;
        this.retriever = retriever;
        this.ai = ai;
        this.local = local;
        this.marker = marker;
        this.mistakes = mistakes;
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(tx);
        this.clock = clock;
    }

    // ---- requests and views ----

    public record GenerateRequest(@NotNull UUID moduleId, @Size(max = 20) List<UUID> materialIds,
                                  @Size(max = 200) String topic, @Min(MIN_QUESTIONS) @Max(MAX_QUESTIONS) Integer count,
                                  Difficulty difficulty, Boolean shortAnswers) {
    }

    public record AnswerInput(@NotNull UUID questionId, @Min(0) @Max(3) Integer choiceIndex,
                              @Size(max = 2000) String text, Boolean selfCorrect) {
    }

    public record SubmitRequest(@NotNull @Size(max = MAX_QUESTIONS) List<@Valid AnswerInput> answers,
                                Boolean aiMarking) {
    }

    public record MarkRequest(@NotNull Boolean correct) {
    }

    public record ModuleTag(UUID id, String code, String name, String color) {
    }

    public record SourceRef(UUID materialId, String title, Integer page) {
    }

    public record QuestionView(UUID id, int seq, Kind kind, String prompt, List<String> options, String topic,
                               SourceRef source) {
    }

    public record QuizView(UUID id, ModuleTag module, String title, String topic, Difficulty difficulty,
                           GeneratedBy generatedBy, int questionCount, Instant createdAt, List<QuestionView> questions) {
    }

    public record QuizSummary(UUID id, ModuleTag module, String title, String topic, Difficulty difficulty,
                              GeneratedBy generatedBy, int questionCount, Instant createdAt, int attempts,
                              BigDecimal bestScore, BigDecimal lastScore, UUID lastAttemptId) {
    }

    public record ResultItem(UUID answerId, UUID questionId, int seq, Kind kind, String prompt, List<String> options,
                             Integer correctIndex, Integer choiceIndex, String given, String answer,
                             String explanation, boolean correct, MarkedBy markedBy, String feedback, String topic,
                             SourceRef source) {
    }

    public record AttemptResult(UUID id, UUID quizId, String title, ModuleTag module, int correct, int total,
                                BigDecimal score, Instant completedAt, int cardsCreated, UUID mistakesDeckId,
                                List<ResultItem> items) {
    }

    public record AttemptSummary(UUID id, UUID quizId, String title, ModuleTag module, int correct, int total,
                                 BigDecimal score, Instant completedAt) {
    }

    public record WeakTopic(String topic, int asked, int wrong, double accuracy, Instant lastSeen, SourceRef source) {
    }

    public record Overview(long quizzes, long attempts, BigDecimal averageScore, long questionsAnswered,
                           BigDecimal bestScore, boolean aiEnabled) {
    }

    // ---- generate (E12-04) ----

    /** Only saving runs in a transaction: a database connection must not wait for the AI. */
    public QuizView generate(UUID userId, GenerateRequest req) {
        ModuleRef module = academic.requireModule(userId, req.moduleId());
        int count = req.count() == null ? 8 : req.count();
        Difficulty difficulty = req.difficulty() == null ? Difficulty.MEDIUM : req.difficulty();
        boolean shortAnswers = req.shortAnswers() == null || req.shortAnswers();
        String topic = req.topic() == null || req.topic().isBlank() ? null : req.topic().strip();
        List<UUID> materialIds = req.materialIds() == null ? List.of() : req.materialIds();

        List<StoredChunk> found;
        if (topic != null) {
            List<Hit> hits = retriever.search(userId, topic, module.id(), materialIds, Math.max(8, count));
            if (hits.isEmpty()) {
                throw new BadRequestException("NOTHING_FOUND", "Nothing in your notes for this module matches \""
                        + topic + "\". Try another topic or leave it empty.");
            }
            found = hits.stream().map(h -> new StoredChunk(h.chunkId(), h.materialId(), h.materialTitle(),
                    h.moduleId(), h.seq(), h.pageFrom(), h.pageTo(), h.content())).toList();
        } else {
            found = spread(chunks.chunks(userId, module.id(), materialIds), AiQuizWriter.MAX_SOURCES,
                    clock.now().toEpochMilli());
        }
        List<StoredChunk> source = found;
        if (source.isEmpty()) {
            throw new BadRequestException("NO_INDEXED_MATERIALS", "No indexed lecture notes yet. Upload a PDF, slides or "
                    + "a Word file to this module and wait until it shows \"Ready\".");
        }

        List<QuestionDraft> drafts = new ArrayList<>();
        boolean usedAi = false;
        if (ai.available()) {
            drafts.addAll(ai.write(userId, source, count, difficulty, shortAnswers, topic));
            usedAi = !drafts.isEmpty();
        }
        boolean usedLocal = false;
        if (drafts.size() < count) {
            for (QuestionDraft d : local.write(source, count, difficulty, shortAnswers, clock.now().toEpochMilli())) {
                if (drafts.size() >= count) {
                    break;
                }
                if (drafts.stream().noneMatch(x -> x.prompt().equalsIgnoreCase(d.prompt()))) {
                    drafts.add(d);
                    usedLocal = true;
                }
            }
        }
        if (drafts.size() > count) {
            drafts = new ArrayList<>(drafts.subList(0, count));
        }
        if (drafts.size() < MIN_QUESTIONS) {
            throw new BadRequestException("NOT_ENOUGH_CONTENT", "Your notes do not have enough definitions or facts "
                    + "for a quiz yet. Add more material or choose more files.");
        }
        GeneratedBy by = usedAi && usedLocal ? GeneratedBy.MIXED : usedAi ? GeneratedBy.AI : GeneratedBy.LOCAL;
        List<QuestionDraft> ready = drafts;
        return tx.execute(t -> save(userId, module, topic, difficulty, by, title(module, topic, source), ready));
    }

    private QuizView save(UUID userId, ModuleRef module, String topic, Difficulty difficulty, GeneratedBy by,
                          String title, List<QuestionDraft> drafts) {
        Quiz quiz = new Quiz();
        quiz.setUserId(userId);
        quiz.setModuleId(module.id());
        quiz.setTopic(topic);
        quiz.setDifficulty(difficulty);
        quiz.setGeneratedBy(by);
        quiz.setQuestionCount(drafts.size());
        quiz.setTitle(title);
        quizzes.save(quiz);
        int seq = 0;
        List<QuizQuestion> saved = new ArrayList<>();
        for (QuestionDraft d : drafts) {
            QuizQuestion q = new QuizQuestion();
            q.setUserId(userId);
            q.setQuizId(quiz.getId());
            q.setSeq(seq++);
            q.setKind(d.kind());
            q.setPrompt(d.prompt());
            q.setOptions(d.options());
            q.setCorrectIndex(d.correctIndex());
            q.setAnswer(d.answer());
            q.setExplanation(d.explanation());
            q.setTopic(d.topic());
            q.setChunkId(d.source().chunkId());
            q.setMaterialId(d.source().materialId());
            q.setSourceTitle(clip(d.source().materialTitle(), 150));
            q.setPage(d.page());
            saved.add(questions.save(q));
        }
        return view(quiz, module, saved);
    }

    /** Up to {@code max} chunks spread evenly over the material, starting at a varying offset. */
    static List<StoredChunk> spread(List<StoredChunk> all, int max, long seed) {
        if (all.size() <= max) {
            return all;
        }
        List<StoredChunk> out = new ArrayList<>();
        double step = all.size() / (double) max;
        double offset = Math.floorMod(seed, 1000) / 1000.0 * step;
        for (int i = 0; i < max; i++) {
            out.add(all.get(Math.min(all.size() - 1, (int) Math.floor(offset + i * step))));
        }
        return out;
    }

    private static String title(ModuleRef module, String topic, List<StoredChunk> source) {
        if (topic != null) {
            return clip(module.code() + " \u00B7 " + topic, 150);
        }
        List<String> titles = source.stream().map(StoredChunk::materialTitle).distinct().toList();
        return clip(module.code() + " \u00B7 " + (titles.size() == 1 ? titles.get(0) : titles.size() + " materials"),
                150);
    }

    // ---- read ----

    @Transactional(readOnly = true)
    public QuizView quiz(UUID userId, UUID id) {
        Quiz quiz = get(userId, id);
        return view(quiz, academic.moduleRefs(userId).get(quiz.getModuleId()),
                questions.findByQuizIdAndUserIdOrderBySeq(id, userId));
    }

    @Transactional(readOnly = true)
    public List<QuizSummary> list(UUID userId, UUID moduleId) {
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        List<Quiz> list = moduleId == null ? quizzes.findByUserIdOrderByCreatedAtDesc(userId)
                : quizzes.findByUserIdAndModuleIdOrderByCreatedAtDesc(userId, moduleId);
        Map<UUID, List<QuizAttempt>> byQuiz = attempts.findByUserIdOrderByCompletedAtDesc(userId).stream()
                .collect(Collectors.groupingBy(QuizAttempt::getQuizId, LinkedHashMap::new, Collectors.toList()));
        return list.stream().map(q -> {
            List<QuizAttempt> as = byQuiz.getOrDefault(q.getId(), List.of());
            BigDecimal best = as.stream().map(QuizAttempt::getScore).max(BigDecimal::compareTo).orElse(null);
            QuizAttempt last = as.isEmpty() ? null : as.get(0);
            return new QuizSummary(q.getId(), tag(mods.get(q.getModuleId())), q.getTitle(), q.getTopic(),
                    q.getDifficulty(), q.getGeneratedBy(), q.getQuestionCount(), q.getCreatedAt(), as.size(), best,
                    last == null ? null : last.getScore(), last == null ? null : last.getId());
        }).toList();
    }

    /** Correct option per multiple-choice question; for demo data only, never sent to the browser. */
    @Transactional(readOnly = true)
    public Map<UUID, Integer> answerKey(UUID userId, UUID quizId) {
        Map<UUID, Integer> key = new HashMap<>();
        questions.findByQuizIdAndUserIdOrderBySeq(get(userId, quizId).getId(), userId).stream()
                .filter(q -> q.getCorrectIndex() != null).forEach(q -> key.put(q.getId(), q.getCorrectIndex()));
        return key;
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        quizzes.delete(get(userId, id));
    }

    // ---- take and grade (E12-05) ----

    /** Only saving runs in a transaction: a database connection must not wait for the AI. */
    public AttemptResult submit(UUID userId, UUID quizId, SubmitRequest req) {
        Quiz quiz = get(userId, quizId);
        ModuleRef module = academic.requireModule(userId, quiz.getModuleId());
        List<QuizQuestion> qs = questions.findByQuizIdAndUserIdOrderBySeq(quizId, userId);
        Map<UUID, AnswerInput> given = new HashMap<>();
        for (AnswerInput a : req.answers()) {
            given.put(a.questionId(), a);
        }
        if (!qs.stream().map(QuizQuestion::getId).toList().containsAll(given.keySet())) {
            throw new BadRequestException("UNKNOWN_QUESTION", "An answer belongs to a question of another quiz");
        }

        List<ShortAnswerMarker.Item> shortItems = new ArrayList<>();
        for (QuizQuestion q : qs) {
            AnswerInput a = given.get(q.getId());
            if (q.getKind() == Kind.SHORT && (a == null || a.selfCorrect() == null)) {
                shortItems.add(new ShortAnswerMarker.Item("Q" + (q.getSeq() + 1), q.getPrompt(), q.getAnswer(),
                        a == null ? null : a.text()));
            }
        }
        boolean useAi = req.aiMarking() == null || req.aiMarking();
        Map<String, ShortAnswerMarker.Mark> marks = marker.mark(userId, shortItems.stream()
                .filter(i -> i.given() != null && !i.given().isBlank()).toList(), useAi);
        return tx.execute(t -> save(userId, quiz, module, qs, given, marks));
    }

    private AttemptResult save(UUID userId, Quiz quiz, ModuleRef module, List<QuizQuestion> qs,
                               Map<UUID, AnswerInput> given, Map<String, ShortAnswerMarker.Mark> marks) {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setUserId(userId);
        attempt.setQuizId(quiz.getId());
        attempt.setModuleId(quiz.getModuleId());
        attempt.setCompletedAt(clock.now());
        attempt.setTotal(qs.size());
        attempt.setCorrect(0);
        attempt.setScore(BigDecimal.ZERO);
        attempts.save(attempt);

        List<QuizAnswer> saved = new ArrayList<>();
        List<QuizQuestion> wrong = new ArrayList<>();
        for (QuizQuestion q : qs) {
            AnswerInput a = given.get(q.getId());
            QuizAnswer ans = new QuizAnswer();
            ans.setUserId(userId);
            ans.setAttemptId(attempt.getId());
            ans.setQuestionId(q.getId());
            if (q.getKind() == Kind.MCQ) {
                Integer choice = a == null ? null : a.choiceIndex();
                ans.setChoiceIndex(choice);
                ans.setGiven(choice == null || q.getOptions() == null ? null : q.getOptions().get(choice));
                ans.setCorrect(choice != null && choice.equals(q.getCorrectIndex()));
                ans.setMarkedBy(MarkedBy.AUTO);
            } else {
                String text = a == null || a.text() == null ? null : clip(a.text().strip(), 2000);
                ans.setGiven(text == null || text.isEmpty() ? null : text);
                if (a != null && a.selfCorrect() != null) {
                    ans.setCorrect(a.selfCorrect());
                    ans.setMarkedBy(MarkedBy.SELF);
                } else {
                    ShortAnswerMarker.Mark m = marks.get("Q" + (q.getSeq() + 1));
                    if (m == null) {
                        m = new ShortAnswerMarker.Mark(false, MarkedBy.KEYWORDS, "No answer given.");
                    }
                    ans.setCorrect(m.correct());
                    ans.setMarkedBy(m.by());
                    ans.setFeedback(m.feedback());
                }
            }
            if (!ans.isCorrect()) {
                wrong.add(q);
            }
            saved.add(answers.save(ans));
        }
        rescore(attempt, saved);
        MistakeCards.Result cards = mistakes.add(userId, module, wrong);
        return result(attempt, quiz, module, qs, saved, cards.created(), cards.deckId());
    }

    /** Self-marking: the student overrides how a short answer (or any answer) was marked. */
    @Transactional
    public AttemptResult mark(UUID userId, UUID answerId, boolean correct) {
        QuizAnswer answer = answers.findByIdAndUserId(answerId, userId).orElseThrow(() -> new NotFoundException("Answer"));
        QuizAttempt attempt = attempts.findByIdAndUserId(answer.getAttemptId(), userId)
                .orElseThrow(() -> new NotFoundException("Attempt"));
        Quiz quiz = get(userId, attempt.getQuizId());
        ModuleRef module = academic.requireModule(userId, quiz.getModuleId());
        List<QuizQuestion> qs = questions.findByQuizIdAndUserIdOrderBySeq(quiz.getId(), userId);
        if (qs.stream().filter(q -> q.getId().equals(answer.getQuestionId())).anyMatch(q -> q.getKind() == Kind.MCQ)) {
            throw new BadRequestException("AUTO_MARKED", "Multiple-choice answers are marked automatically");
        }
        answer.setCorrect(correct);
        answer.setMarkedBy(MarkedBy.SELF);
        List<QuizAnswer> all = answers.findByAttemptIdAndUserId(attempt.getId(), userId);
        rescore(attempt, all);
        int created = 0;
        UUID deckId = null;
        if (!correct) {
            MistakeCards.Result r = mistakes.add(userId, module, qs.stream()
                    .filter(q -> q.getId().equals(answer.getQuestionId())).toList());
            created = r.created();
            deckId = r.deckId();
        }
        return result(attempt, quiz, module, qs, all, created, deckId);
    }

    @Transactional(readOnly = true)
    public AttemptResult attempt(UUID userId, UUID attemptId) {
        QuizAttempt attempt = attempts.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new NotFoundException("Attempt"));
        Quiz quiz = get(userId, attempt.getQuizId());
        return result(attempt, quiz, academic.moduleRefs(userId).get(quiz.getModuleId()),
                questions.findByQuizIdAndUserIdOrderBySeq(quiz.getId(), userId),
                answers.findByAttemptIdAndUserId(attemptId, userId), 0, null);
    }

    /** Quiz history (E12-05), newest first; optionally for one module. */
    @Transactional(readOnly = true)
    public List<AttemptSummary> history(UUID userId, UUID moduleId, int limit) {
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        Map<UUID, Quiz> byId = quizzes.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .collect(Collectors.toMap(Quiz::getId, Function.identity()));
        return attempts.findByUserIdOrderByCompletedAtDesc(userId).stream()
                .filter(a -> moduleId == null || moduleId.equals(a.getModuleId()))
                .limit(Math.max(1, Math.min(limit, 200)))
                .map(a -> {
                    Quiz q = byId.get(a.getQuizId());
                    return new AttemptSummary(a.getId(), a.getQuizId(), q == null ? "Quiz" : q.getTitle(),
                            tag(mods.get(a.getModuleId())), a.getCorrect(), a.getTotal(), a.getScore(),
                            a.getCompletedAt());
                }).toList();
    }

    @Transactional(readOnly = true)
    public Overview overview(UUID userId) {
        List<QuizAttempt> all = attempts.findByUserIdOrderByCompletedAtDesc(userId);
        BigDecimal avg = all.isEmpty() ? null : all.stream().map(QuizAttempt::getScore).reduce(BigDecimal.ZERO,
                BigDecimal::add).divide(BigDecimal.valueOf(all.size()), 1, RoundingMode.HALF_UP);
        BigDecimal best = all.stream().map(QuizAttempt::getScore).max(BigDecimal::compareTo).orElse(null);
        long answered = all.stream().mapToLong(QuizAttempt::getTotal).sum();
        return new Overview(quizzes.findByUserIdOrderByCreatedAtDesc(userId).size(), all.size(), avg, answered, best,
                ai.available());
    }

    // ---- weak topics (E12-06) ----

    /**
     * Topics answered wrong in the last 120 days, weakest first. A topic is weak when under 60% of its answers
     * were right; the last source page is shown so the student knows what to re-read.
     */
    @Transactional(readOnly = true)
    public List<WeakTopic> weakTopics(UUID userId, UUID moduleId) {
        if (moduleId != null) {
            academic.requireModule(userId, moduleId);
        }
        Instant since = clock.now().minus(120, ChronoUnit.DAYS);
        List<Object> args = new ArrayList<>(List.of(userId, Timestamp.from(since)));
        String scope = "";
        if (moduleId != null) {
            scope = " and t.module_id = ?";
            args.add(moduleId);
        }
        return jdbc.query("""
                select lower(q.topic) as k, (array_agg(q.topic order by a.created_at desc))[1] as topic,
                       count(*) as asked, count(*) filter (where not a.correct) as wrong,
                       max(a.created_at) as last_seen,
                       (array_agg(q.material_id order by a.created_at desc))[1] as material_id,
                       (array_agg(q.source_title order by a.created_at desc))[1] as source_title,
                       (array_agg(q.page order by a.created_at desc))[1] as page
                from quiz_answers a
                join quiz_questions q on q.id = a.question_id
                join quiz_attempts t on t.id = a.attempt_id
                where a.user_id = ? and a.created_at >= ?""" + scope + """
                 group by lower(q.topic)
                having count(*) filter (where not a.correct) > 0
                """, (rs, i) -> {
                    int asked = rs.getInt("asked");
                    int wrong = rs.getInt("wrong");
                    Integer page = (Integer) rs.getObject("page");
                    return new WeakTopic(rs.getString("topic"), asked, wrong,
                            Math.round((asked - wrong) * 1000.0 / asked) / 1000.0,
                            rs.getTimestamp("last_seen").toInstant(),
                            new SourceRef(rs.getObject("material_id", UUID.class), rs.getString("source_title"), page));
                }, args.toArray()).stream()
                .filter(w -> w.accuracy() < WEAK_BELOW)
                .sorted((a, b) -> a.accuracy() != b.accuracy() ? Double.compare(a.accuracy(), b.accuracy())
                        : a.wrong() != b.wrong() ? Integer.compare(b.wrong(), a.wrong())
                        : b.lastSeen().compareTo(a.lastSeen()))
                .limit(12).toList();
    }

    // ---- helpers ----

    private static void rescore(QuizAttempt attempt, List<QuizAnswer> all) {
        int correct = (int) all.stream().filter(QuizAnswer::isCorrect).count();
        attempt.setCorrect(correct);
        attempt.setScore(BigDecimal.valueOf(correct * 100.0 / Math.max(1, attempt.getTotal()))
                .setScale(2, RoundingMode.HALF_UP));
    }

    private AttemptResult result(QuizAttempt attempt, Quiz quiz, ModuleRef module, List<QuizQuestion> qs,
                                 List<QuizAnswer> all, int cardsCreated, UUID deckId) {
        Map<UUID, QuizAnswer> byQuestion = all.stream().collect(Collectors.toMap(QuizAnswer::getQuestionId,
                Function.identity(), (a, b) -> a));
        List<ResultItem> items = qs.stream().map(q -> {
            QuizAnswer a = byQuestion.get(q.getId());
            return new ResultItem(a == null ? null : a.getId(), q.getId(), q.getSeq(), q.getKind(), q.getPrompt(),
                    q.getOptions(), q.getCorrectIndex(), a == null ? null : a.getChoiceIndex(),
                    a == null ? null : a.getGiven(), q.getAnswer(), q.getExplanation(), a != null && a.isCorrect(),
                    a == null ? MarkedBy.AUTO : a.getMarkedBy(), a == null ? null : a.getFeedback(), q.getTopic(),
                    source(q));
        }).toList();
        return new AttemptResult(attempt.getId(), quiz.getId(), quiz.getTitle(), tag(module), attempt.getCorrect(),
                attempt.getTotal(), attempt.getScore(), attempt.getCompletedAt(), cardsCreated, deckId, items);
    }

    private QuizView view(Quiz quiz, ModuleRef module, List<QuizQuestion> qs) {
        return new QuizView(quiz.getId(), tag(module), quiz.getTitle(), quiz.getTopic(), quiz.getDifficulty(),
                quiz.getGeneratedBy(), quiz.getQuestionCount(), quiz.getCreatedAt(), qs.stream()
                .map(q -> new QuestionView(q.getId(), q.getSeq(), q.getKind(), q.getPrompt(), q.getOptions(),
                        q.getTopic(), source(q))).toList());
    }

    private static SourceRef source(QuizQuestion q) {
        return q.getSourceTitle() == null ? null : new SourceRef(q.getMaterialId(), q.getSourceTitle(), q.getPage());
    }

    private static ModuleTag tag(ModuleRef m) {
        return m == null ? null : new ModuleTag(m.id(), m.code(), m.name(), m.color());
    }

    private Quiz get(UUID userId, UUID id) {
        return quizzes.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Quiz"));
    }

    private static String clip(String s, int max) {
        return s == null ? null : s.length() <= max ? s : s.substring(0, max);
    }
}
