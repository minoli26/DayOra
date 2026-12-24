package com.dayora.assistant.web;

import com.dayora.assistant.service.AssistantService;
import com.dayora.common.api.ApiError;
import com.dayora.common.exception.ApiException;
import com.dayora.common.time.AppClock;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Sends an answer while it is written (E27-02), as server-sent events: {@code text} for every part, then {@code done}
 * with the saved reply, or {@code error}. When the browser leaves, the answer is still finished and saved.
 */
@Component
class AnswerStream {

    private static final Logger log = LoggerFactory.getLogger(AnswerStream.class);
    private static final String PATH = "/api/assistant/chat/stream";

    private final AssistantService service;
    private final AppClock clock;
    private final ExecutorService answers = Executors.newVirtualThreadPerTaskExecutor();

    AnswerStream(AssistantService service, AppClock clock) {
        this.service = service;
        this.clock = clock;
    }

    record Part(String text) {
    }

    SseEmitter start(UUID userId, String message) {
        SseEmitter out = new SseEmitter(0L); // the model call has its own time limit
        AtomicBoolean open = new AtomicBoolean(true);
        out.onCompletion(() -> open.set(false));
        out.onError(e -> open.set(false));
        Map<String, String> logContext = MDC.getCopyOfContextMap();
        answers.execute(() -> {
            if (logContext != null) {
                MDC.setContextMap(logContext);
            }
            try {
                Object reply = service.chat(userId, message, part -> send(out, open, "text", new Part(part)));
                send(out, open, "done", reply);
            } catch (ApiException e) {
                send(out, open, "error", error(e.getStatus(), e.getCode(), e.getMessage()));
            } catch (RuntimeException e) {
                log.error("Assistant answer failed", e);
                send(out, open, "error", error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                        "Something went wrong. Please try again."));
            }
            out.complete();
        });
        return out;
    }

    private ApiError error(HttpStatus status, String code, String message) {
        return new ApiError(code, message, status.value(), PATH, clock.now(), List.of());
    }

    private static void send(SseEmitter out, AtomicBoolean open, String event, Object data) {
        if (!open.get()) {
            return;
        }
        try {
            out.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            open.set(false); // the browser is gone
        }
    }
}
