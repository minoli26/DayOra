package com.dayora.study.rag.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.study.rag.quiz.service.QuizService;
import com.dayora.study.rag.quiz.service.QuizService.AttemptResult;
import com.dayora.study.rag.quiz.service.QuizService.AttemptSummary;
import com.dayora.study.rag.quiz.service.QuizService.GenerateRequest;
import com.dayora.study.rag.quiz.service.QuizService.MarkRequest;
import com.dayora.study.rag.quiz.service.QuizService.Overview;
import com.dayora.study.rag.quiz.service.QuizService.QuizSummary;
import com.dayora.study.rag.quiz.service.QuizService.QuizView;
import com.dayora.study.rag.quiz.service.QuizService.SubmitRequest;
import com.dayora.study.rag.quiz.service.QuizService.WeakTopic;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Quizzes")
@RestController
@RequestMapping("/api")
public class QuizController {

    private final QuizService quizzes;

    public QuizController(QuizService quizzes) {
        this.quizzes = quizzes;
    }

    @Operation(summary = "Generate a quiz from lecture materials or a topic (E12-04)")
    @PostMapping("/quizzes")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizView generate(@Valid @RequestBody GenerateRequest req) {
        return quizzes.generate(CurrentUser.id(), req);
    }

    @GetMapping("/quizzes")
    public List<QuizSummary> list(@RequestParam(required = false) UUID moduleId) {
        return quizzes.list(CurrentUser.id(), moduleId);
    }

    @GetMapping("/quizzes/overview")
    public Overview overview() {
        return quizzes.overview(CurrentUser.id());
    }

    @Operation(summary = "A quiz to take; answers are not included")
    @GetMapping("/quizzes/{id}")
    public QuizView quiz(@PathVariable UUID id) {
        return quizzes.quiz(CurrentUser.id(), id);
    }

    @DeleteMapping("/quizzes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        quizzes.delete(CurrentUser.id(), id);
    }

    @Operation(summary = "Submit answers: MCQs auto-graded, short answers AI-assisted or self-marked (E12-05)")
    @PostMapping("/quizzes/{id}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResult submit(@PathVariable UUID id, @Valid @RequestBody SubmitRequest req) {
        return quizzes.submit(CurrentUser.id(), id, req);
    }

    @Operation(summary = "Quiz history (E12-05)")
    @GetMapping("/quiz-attempts")
    public List<AttemptSummary> history(@RequestParam(required = false) UUID moduleId,
                                        @RequestParam(defaultValue = "50") int limit) {
        return quizzes.history(CurrentUser.id(), moduleId, limit);
    }

    @GetMapping("/quiz-attempts/{id}")
    public AttemptResult attempt(@PathVariable UUID id) {
        return quizzes.attempt(CurrentUser.id(), id);
    }

    @Operation(summary = "Self-mark an answer (E12-05)")
    @PutMapping("/quiz-answers/{id}")
    public AttemptResult mark(@PathVariable UUID id, @Valid @RequestBody MarkRequest req) {
        return quizzes.mark(CurrentUser.id(), id, req.correct());
    }

    @Operation(summary = "Weak topics from quiz answers (E12-06)")
    @GetMapping("/quizzes/weak-topics")
    public List<WeakTopic> weakTopics(@RequestParam(required = false) UUID moduleId) {
        return quizzes.weakTopics(CurrentUser.id(), moduleId);
    }

    @GetMapping("/modules/{moduleId}/weak-topics")
    public List<WeakTopic> moduleWeakTopics(@PathVariable UUID moduleId) {
        return quizzes.weakTopics(CurrentUser.id(), moduleId);
    }
}
