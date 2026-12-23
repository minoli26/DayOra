package com.dayora.study.rag.seed;

import com.dayora.common.storage.StorageService;
import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleDto;
import com.dayora.study.material.service.MaterialService;
import com.dayora.study.material.service.MaterialService.CreateRequest;
import com.dayora.study.rag.index.MaterialIndexer;
import com.dayora.study.rag.quiz.domain.Quiz.Difficulty;
import com.dayora.study.rag.quiz.domain.QuizQuestion.Kind;
import com.dayora.study.rag.quiz.service.QuizService;
import com.dayora.study.rag.quiz.service.QuizService.AnswerInput;
import com.dayora.study.rag.quiz.service.QuizService.GenerateRequest;
import com.dayora.study.rag.quiz.service.QuizService.QuestionView;
import com.dayora.study.rag.quiz.service.QuizService.QuizView;
import com.dayora.study.rag.quiz.service.QuizService.SubmitRequest;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Demo lecture PDFs, indexed for RAG, and one quiz already taken, so the demo shows quizzes, weak topics, mistake
 * flashcards and "Ask my notes" straight away (E00-11 + E12). The PDFs are generated here, so the demo has no
 * third-party lecture content.
 */
@Component
public class LectureNotesSeedContributor implements SeedContributor {

    private static final Logger log = LoggerFactory.getLogger(LectureNotesSeedContributor.class);

    private final AcademicService academic;
    private final MaterialService materials;
    private final StorageService storage;
    private final MaterialIndexer indexer;
    private final QuizService quizzes;

    public LectureNotesSeedContributor(AcademicService academic, MaterialService materials, StorageService storage,
                                       MaterialIndexer indexer, QuizService quizzes) {
        this.academic = academic;
        this.materials = materials;
        this.storage = storage;
        this.indexer = indexer;
        this.quizzes = quizzes;
    }

    @Override
    public int order() {
        return 42;
    }

    @Override
    public String name() {
        return "lecture notes and quizzes";
    }

    @Override
    public void seed(SeedContext ctx) {
        UUID user = ctx.userId();
        List<ModuleDto> modules = academic.listModules(user, null);
        Optional<ModuleDto> se = modules.stream().filter(m -> m.code().equals("SE2020")).findFirst();
        Optional<ModuleDto> ds = modules.stream().filter(m -> m.code().equals("IT2030")).findFirst();
        if (se.isEmpty() || ds.isEmpty()) {
            return;
        }
        try {
            add(user, se.get().id(), "Lecture 05 - Architectural Styles.pdf", 5, DemoLectures.ARCHITECTURE);
            add(user, ds.get().id(), "Lecture 06 - Trees and Hashing.pdf", 6, DemoLectures.TREES);
        } catch (RuntimeException e) {
            // object storage is not running (for example a seed without the S3 container): skip lecture notes
            log.warn("Demo lecture notes skipped: {}", e.getMessage());
            return;
        }
        QuizView quiz = quizzes.generate(user, new GenerateRequest(se.get().id(), null, null, 8, Difficulty.MEDIUM,
                true));
        var key = quizzes.answerKey(user, quiz.id());
        List<AnswerInput> answers = new ArrayList<>();
        int i = 0;
        for (QuestionView q : quiz.questions()) {
            boolean right = i++ % 3 != 1; // about two thirds right, so there are weak topics and mistake cards
            if (q.kind() == Kind.MCQ) {
                int correct = key.get(q.id());
                answers.add(new AnswerInput(q.id(), right ? correct : (correct + 1) % 4, null, null));
            } else {
                answers.add(new AnswerInput(q.id(), null, right ? "Answered from memory in the demo" : null, right));
            }
        }
        quizzes.submit(user, quiz.id(), new SubmitRequest(answers, false));
    }

    private void add(UUID user, UUID moduleId, String fileName, int week, String[][] pages) {
        byte[] pdf = pdf(pages);
        String key = storage.store(user, "materials", fileName, "application/pdf", pdf);
        var m = materials.create(user, moduleId, new CreateRequest(key, null, fileName, "application/pdf", pdf.length,
                week, "Lecture slides and notes for week " + week), false);
        indexer.index(user, m.id());
    }

    /** Each page: a heading followed by paragraphs. */
    static byte[] pdf(String[][] pages) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 56, 56, 64, 64);
        PdfWriter.getInstance(doc, out);
        doc.open();
        Font heading = new Font(Font.HELVETICA, 18, Font.BOLD);
        Font body = new Font(Font.HELVETICA, 11);
        boolean first = true;
        for (String[] page : pages) {
            if (!first) {
                doc.newPage();
            }
            first = false;
            Paragraph h = new Paragraph(page[0], heading);
            h.setSpacingAfter(12);
            doc.add(h);
            for (int i = 1; i < page.length; i++) {
                Paragraph p = new Paragraph(page[i], body);
                p.setSpacingAfter(8);
                doc.add(p);
            }
        }
        doc.close();
        return out.toByteArray();
    }
}
