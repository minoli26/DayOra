package com.dayora.assistant.web;

import com.dayora.assistant.service.AssistantService.ActionDto;
import com.dayora.assistant.service.AssistantService.ChatReply;
import com.dayora.assistant.service.AssistantService.ChatRequest;
import com.dayora.assistant.service.AssistantService.Conversation;
import com.dayora.assistant.service.AssistantService;
import com.dayora.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "Assistant", description = "E27 conversational AI assistant")
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService service;
    private final AnswerStream answers;

    public AssistantController(AssistantService service, AnswerStream answers) {
        this.service = service;
        this.answers = answers;
    }

    @Operation(summary = "The conversation, today's AI usage and suggested questions")
    @GetMapping
    public Conversation conversation() {
        return service.conversation(CurrentUser.id());
    }

    @Operation(summary = "Ask the assistant; changes it proposes wait for confirmation")
    @PostMapping("/chat")
    public ChatReply chat(@Valid @RequestBody ChatRequest req) {
        return service.chat(CurrentUser.id(), req.message());
    }

    @Operation(summary = "Ask the assistant and get the answer in parts while it is written (server-sent events)")
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@Valid @RequestBody ChatRequest req) {
        return ResponseEntity.ok().header("X-Accel-Buffering", "no") // the web server must pass on every part at once
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(answers.start(CurrentUser.id(), req.message()));
    }

    @Operation(summary = "Confirm a proposed change: it is saved now")
    @PostMapping("/actions/{id}/confirm")
    public ActionDto confirm(@PathVariable UUID id) {
        return service.decide(CurrentUser.id(), id, true);
    }

    @Operation(summary = "Cancel a proposed change")
    @PostMapping("/actions/{id}/cancel")
    public ActionDto cancel(@PathVariable UUID id) {
        return service.decide(CurrentUser.id(), id, false);
    }

    @Operation(summary = "Delete the conversation")
    @DeleteMapping
    public ResponseEntity<Void> clear() {
        service.clear(CurrentUser.id());
        return ResponseEntity.noContent().build();
    }
}
