package com.dayora.finance.smartentry.service;

import com.dayora.common.exception.ApiException;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.storage.FileTypes;
import com.dayora.common.time.AppClock;
import com.dayora.finance.smartentry.ai.LlmExpenseParser;
import com.dayora.finance.smartentry.domain.SmartEntryCorrection;
import com.dayora.finance.smartentry.ocr.OcrEngine;
import com.dayora.finance.smartentry.repository.SmartEntryCorrectionRepository;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionDto;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.repository.TransactionRepository;
import com.dayora.finance.transaction.service.CategoryService;
import com.dayora.finance.transaction.service.TransactionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * E08 smart expense entry: rules first (E08-01), the per-user classifier for the category (E08-03), Claude as a
 * fallback when the rules could not cope (E08-02), corrections fed back into training (E08-04) and receipt OCR
 * (E08-05). Nothing is saved until the user confirms the suggestion.
 */
@Service
public class SmartEntryService {

    public enum Source { TEXT, VOICE, RECEIPT }

    public enum Parser { RULES, AI, RECEIPT }

    public record ParseRequest(@NotBlank @Size(max = 500) String text, Source source) {
    }

    public record CategoryGuess(UUID categoryId, String name, String parentName, double confidence) {
    }

    public record Suggestion(String text, Source source, Parser parser, Transaction.Type type, BigDecimal amount,
                             Instant occurredAt, String merchant, Transaction.PaymentMethod paymentMethod,
                             Transaction.IncomeType incomeType, String note, CategoryGuess category,
                             List<CategoryGuess> alternatives, List<String> warnings, String ocrText) {
    }

    /**
     * @param predictedCategoryId what {@link #parse} suggested, so a different choice is recorded as a correction
     */
    public record ConfirmRequest(@Size(max = 500) String text, @NotNull Source source, UUID predictedCategoryId,
                                 @NotNull @Valid TransactionRequest transaction) {
    }

    public record Status(boolean aiEnabled, boolean ocrEnabled, int trainingSamples, long corrections) {
    }

    static final double CONFIDENT = 0.45;
    private static final Duration MODEL_TTL = Duration.ofHours(6);
    private static final Set<String> IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/jpg", "image/webp",
            "image/tiff", "image/bmp", "image/gif");
    private static final Logger log = LoggerFactory.getLogger(SmartEntryService.class);

    private record Cached(Optional<CategoryClassifier> classifier, Instant trainedAt) {
    }

    private final CategoryService categories;
    private final TransactionService transactions;
    private final TransactionRepository transactionRepository;
    private final SmartEntryCorrectionRepository corrections;
    private final LlmExpenseParser llm;
    private final OcrEngine ocr;
    private final AppClock clock;
    private final Map<UUID, Cached> models = new ConcurrentHashMap<>();

    public SmartEntryService(CategoryService categories, TransactionService transactions,
                             TransactionRepository transactionRepository, SmartEntryCorrectionRepository corrections,
                             LlmExpenseParser llm, OcrEngine ocr, AppClock clock) {
        this.categories = categories;
        this.transactions = transactions;
        this.transactionRepository = transactionRepository;
        this.corrections = corrections;
        this.llm = llm;
        this.ocr = ocr;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Status status(UUID userId) {
        int samples = classifier(userId).map(CategoryClassifier::samples).orElse(0);
        return new Status(llm.enabled(), ocr.available(), samples, corrections.countByUserId(userId));
    }

    /** No transaction: a database connection must not wait for the AI. */
    public Suggestion parse(UUID userId, ParseRequest req) {
        Source source = req.source() == null ? Source.TEXT : req.source();
        LocalDate today = clock.today();
        ParsedText rules = ExpenseTextParser.parse(req.text(), today);
        Leaves leaves = leaves(userId);
        List<CategoryGuess> ranked = rank(userId, leaves, classifierText(rules));

        boolean confident = !ranked.isEmpty() && ranked.get(0).confidence() >= CONFIDENT;
        boolean needAi = !rules.hasAmount() || (rules.type() == Transaction.Type.EXPENSE && !confident);
        if (needAi && llm.enabled()) {
            Optional<LlmExpenseParser.Result> ai = llm.parse(userId, req.text(), today, leaves.names());
            if (ai.isPresent()) {
                return merge(req.text(), source, rules, ranked, ai.get(), leaves, today);
            }
        }
        return suggestion(req.text(), source, Parser.RULES, rules, ranked, today, null);
    }

    /** No transaction: a database connection must not wait for the OCR program. */
    public Suggestion receipt(UUID userId, byte[] image, String contentType) {
        if (!ocr.available()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "OCR_UNAVAILABLE",
                    "Receipt scanning is not available on this server");
        }
        if (image == null || image.length == 0) {
            throw new BadRequestException("EMPTY_FILE", "Choose a photo of the receipt");
        }
        if (contentType == null || !IMAGE_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new BadRequestException("UNSUPPORTED_FILE", "Upload a photo (PNG or JPEG) of the receipt");
        }
        if (IMAGE_TYPES.stream().noneMatch(t -> FileTypes.matches(image, t))) {
            throw new BadRequestException("UNSUPPORTED_FILE", "This file is not a photo. Upload a PNG or JPEG of the receipt");
        }
        String text;
        try {
            text = ocr.read(image);
        } catch (IOException e) {
            log.warn("Receipt OCR failed: {}", e.getMessage());
            throw new BadRequestException("OCR_FAILED", "Could not read that photo. Try a sharper, well-lit picture.");
        }
        LocalDate today = clock.today();
        ParsedText parsed = ReceiptParser.parse(text, today);
        List<CategoryGuess> ranked = rank(userId, leaves(userId), classifierText(parsed));
        String shown = text.length() > 4000 ? text.substring(0, 4000) : text;
        return suggestion(parsed.merchant() == null ? "" : parsed.merchant(), Source.RECEIPT, Parser.RECEIPT, parsed,
                ranked, today, shown);
    }

    /** Saves the (possibly edited) suggestion as a real transaction and learns from any category change. */
    @Transactional
    public TransactionDto confirm(UUID userId, ConfirmRequest req) {
        TransactionRequest tx = req.transaction();
        if (tx.type() == Transaction.Type.TRANSFER) {
            throw new BadRequestException("TRANSFER_NOT_SUPPORTED", "Use the transfer screen to move money between wallets");
        }
        TransactionDto saved = transactions.create(userId, tx);
        String text = req.text() == null ? "" : req.text().strip();
        if (tx.type() == Transaction.Type.EXPENSE && saved.categoryId() != null && !text.isEmpty()
                && !Objects.equals(saved.categoryId(), req.predictedCategoryId())) {
            SmartEntryCorrection c = new SmartEntryCorrection();
            c.setUserId(userId);
            c.setInputText(text.length() > 500 ? text.substring(0, 500) : text);
            c.setPredictedCategoryId(req.predictedCategoryId() != null
                    && categories.all(userId).containsKey(req.predictedCategoryId()) ? req.predictedCategoryId() : null);
            c.setCategoryId(saved.categoryId());
            c.setSource(SmartEntryCorrection.Source.valueOf(req.source().name()));
            corrections.save(c);
        }
        models.remove(userId);
        return saved;
    }

    /** Nightly: drop every cached model and rebuild the ones for people who have taught it something. */
    @Transactional(readOnly = true)
    public int retrainAll() {
        models.clear();
        int n = 0;
        for (UUID userId : corrections.findUserIds()) {
            models.put(userId, new Cached(train(userId), clock.now()));
            n++;
        }
        return n;
    }

    // ---------- internals ----------

    private Suggestion merge(String text, Source source, ParsedText rules, List<CategoryGuess> ranked,
                             LlmExpenseParser.Result ai, Leaves leaves, LocalDate today) {
        ParsedText p = ai.parsed();
        ParsedText merged = new ParsedText(p.type(),
                rules.hasAmount() ? rules.amount() : p.amount(),
                rules.date() != null ? rules.date() : p.date(),
                rules.merchant() != null ? rules.merchant() : p.merchant(),
                rules.paymentMethod() != null ? rules.paymentMethod() : p.paymentMethod(),
                p.description() == null || p.description().isBlank() ? rules.description() : p.description(),
                new ArrayList<>(p.warnings()));
        List<CategoryGuess> list = new ArrayList<>(ranked);
        CategoryGuess aiPick = leaves.byName(ai.categoryName());
        if (aiPick != null && merged.type() == Transaction.Type.EXPENSE) {
            list.removeIf(g -> g.categoryId().equals(aiPick.categoryId()));
            double conf = ranked.stream().filter(g -> g.categoryId().equals(aiPick.categoryId()))
                    .mapToDouble(CategoryGuess::confidence).findFirst().orElse(0);
            list.add(0, new CategoryGuess(aiPick.categoryId(), aiPick.name(), aiPick.parentName(), Math.max(conf, 0.8)));
        }
        return suggestion(text, source, Parser.AI, merged, list, today, null);
    }

    private Suggestion suggestion(String text, Source source, Parser parser, ParsedText p, List<CategoryGuess> ranked,
                                  LocalDate today, String ocrText) {
        List<String> warnings = new ArrayList<>(p.warnings());
        boolean expense = p.type() != Transaction.Type.INCOME;
        CategoryGuess best = expense && !ranked.isEmpty() ? ranked.get(0) : null;
        if (expense && (best == null || best.confidence() < CONFIDENT)) {
            warnings.add("Not sure about the category - please check it.");
        }
        List<CategoryGuess> alternatives = expense && ranked.size() > 1
                ? List.copyOf(ranked.subList(1, Math.min(4, ranked.size()))) : List.of();
        LocalDate date = p.date() == null ? today : p.date();
        Instant when = date.equals(today) ? clock.now() : date.atTime(12, 0).atZone(clock.zone()).toInstant();
        String note = p.description() == null || p.description().isBlank() ? null : capitalise(p.description());
        return new Suggestion(text, source, parser, expense ? Transaction.Type.EXPENSE : Transaction.Type.INCOME,
                p.amount(), when, p.merchant(), p.paymentMethod() == null ? Transaction.PaymentMethod.CASH : p.paymentMethod(),
                expense ? null : incomeType(text), note, best, alternatives, List.copyOf(warnings), ocrText);
    }

    private List<CategoryGuess> rank(UUID userId, Leaves leaves, String text) {
        Optional<CategoryClassifier> model = classifier(userId);
        if (model.isEmpty()) {
            return List.of();
        }
        List<CategoryGuess> out = new ArrayList<>();
        for (CategoryClassifier.Guess g : model.get().predict(text, 6)) {
            CategoryGuess c = leaves.byId(UUID.fromString(g.label()), g.confidence());
            if (c != null) {
                out.add(c);
            }
        }
        return out;
    }

    private Optional<CategoryClassifier> classifier(UUID userId) {
        Cached c = models.get(userId);
        if (c == null || c.trainedAt().plus(MODEL_TTL).isBefore(clock.now())) {
            c = new Cached(train(userId), clock.now());
            models.put(userId, c);
        }
        return c.classifier();
    }

    /** Built-in examples once, the user's own past expenses twice and their corrections three times. */
    private Optional<CategoryClassifier> train(UUID userId) {
        Leaves leaves = leaves(userId);
        List<CategoryClassifier.Sample> samples = new ArrayList<>();
        for (String row : TrainingCorpus.EXAMPLES) {
            int bar = row.indexOf('|');
            CategoryGuess g = leaves.byPath(row.substring(0, bar));
            if (g != null) {
                samples.add(new CategoryClassifier.Sample(row.substring(bar + 1), g.categoryId().toString()));
            }
        }
        Instant now = clock.now();
        List<Transaction> past = transactionRepository.findInRange(userId, List.of(Transaction.Type.EXPENSE),
                now.minus(Duration.ofDays(365)), now.plusSeconds(1));
        int used = 0;
        for (int i = past.size() - 1; i >= 0 && used < 2000; i--) {
            Transaction t = past.get(i);
            String text = join(t.getNote(), t.getMerchant());
            if (t.getCategoryId() != null && leaves.contains(t.getCategoryId()) && !text.isBlank()) {
                CategoryClassifier.Sample s = new CategoryClassifier.Sample(text, t.getCategoryId().toString());
                samples.add(s);
                samples.add(s);
                used++;
            }
        }
        for (SmartEntryCorrection c : corrections.findTop500ByUserIdOrderByCreatedAtDesc(userId)) {
            if (leaves.contains(c.getCategoryId())) {
                String text = ExpenseTextParser.parse(c.getInputText(), clock.today()).description();
                CategoryClassifier.Sample s = new CategoryClassifier.Sample(
                        text.isBlank() ? c.getInputText() : text, c.getCategoryId().toString());
                Collections.addAll(samples, s, s, s);
            }
        }
        return CategoryClassifier.train(samples);
    }

    private static String classifierText(ParsedText p) {
        return join(p.description(), p.merchant());
    }

    private static String join(String a, String b) {
        return ((a == null ? "" : a) + " " + (b == null ? "" : b)).strip();
    }

    static Transaction.IncomeType incomeType(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (t.contains("salary")) {
            return Transaction.IncomeType.SALARY;
        }
        if (t.contains("allowance") || t.contains("pocket money") || t.contains("from home")) {
            return Transaction.IncomeType.ALLOWANCE;
        }
        if (t.contains("scholarship") || t.contains("mahapola") || t.contains("bursary")) {
            return Transaction.IncomeType.SCHOLARSHIP;
        }
        if (t.contains("shift") || t.contains("part time") || t.contains("part-time") || t.contains("freelance")
                || t.contains("tuition") || t.contains("wage")) {
            return Transaction.IncomeType.PART_TIME;
        }
        return Transaction.IncomeType.OTHER;
    }

    private static String capitalise(String s) {
        String t = s.strip();
        return t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    private Leaves leaves(UUID userId) {
        return new Leaves(categories.all(userId));
    }

    /** The categories an expense can be booked to: visible ones with no sub-categories. */
    private static final class Leaves {
        private final Map<UUID, Category> all;
        private final Map<UUID, Category> leaves = new HashMap<>();

        Leaves(Map<UUID, Category> all) {
            this.all = all;
            Set<UUID> parents = new HashSet<>();
            all.values().forEach(c -> {
                if (c.getParentId() != null) {
                    parents.add(c.getParentId());
                }
            });
            all.values().stream().filter(c -> !c.isHidden() && !parents.contains(c.getId()))
                    .forEach(c -> leaves.put(c.getId(), c));
        }

        boolean contains(UUID id) {
            return leaves.containsKey(id);
        }

        CategoryGuess byId(UUID id, double confidence) {
            Category c = leaves.get(id);
            return c == null ? null : new CategoryGuess(c.getId(), c.getName(), parentName(c), confidence);
        }

        /** "Parent>Child" or "Parent" as used in the training corpus ('/' appears inside real category names). */
        CategoryGuess byPath(String path) {
            int gt = path.indexOf('>');
            String parent = gt < 0 ? null : path.substring(0, gt).strip();
            String name = (gt < 0 ? path : path.substring(gt + 1)).strip();
            for (Category c : leaves.values()) {
                if (c.getName().equalsIgnoreCase(name) && Objects.equals(lower(parentName(c)), lower(parent))) {
                    return byId(c.getId(), 0);
                }
            }
            return null;
        }

        /** Accepts the "Parent > Child" form we show the AI, or a plain leaf name. */
        CategoryGuess byName(String name) {
            if (name == null) {
                return null;
            }
            int gt = name.lastIndexOf('>');
            CategoryGuess g = gt < 0 ? null : byPath(name);
            if (g != null) {
                return g;
            }
            String leaf = (gt < 0 ? name : name.substring(gt + 1)).strip();
            return leaves.values().stream().filter(c -> c.getName().equalsIgnoreCase(leaf)).findFirst()
                    .map(c -> byId(c.getId(), 0)).orElse(null);
        }

        List<String> names() {
            return leaves.values().stream()
                    .map(c -> parentName(c) == null ? c.getName() : parentName(c) + " > " + c.getName())
                    .sorted().toList();
        }

        private String parentName(Category c) {
            Category p = c.getParentId() == null ? null : all.get(c.getParentId());
            return p == null ? null : p.getName();
        }

        private static String lower(String s) {
            return s == null ? null : s.toLowerCase(Locale.ROOT);
        }
    }
}
