package com.dayora.assistant.service;

import com.dayora.ai.llm.AiUsage;
import com.dayora.ai.llm.AnthropicLlmGateway;
import com.dayora.assistant.tools.AssistantToolbox;
import com.dayora.assistant.tools.UserTools;
import com.dayora.auth.UserDirectory;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.service.TransactionService;
import com.dayora.personal.domain.PersonalTask;
import com.dayora.personal.service.PersonalTaskService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * E27 the conversational assistant. With an API key, Claude answers and calls the tools for every number (E27-01,
 * E27-03); without one, when the daily limit is used up or the model fails, {@link RuleAssistant} answers the common
 * questions with the same tools. Everything sent to the model passes the privacy filter first (E27-05).
 */
@Service
public class AssistantService {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int HISTORY_TURNS = 8;

    private final AssistantModel model;
    private final AiUsage usage;
    private final AssistantToolbox toolbox;
    private final TransactionService transactions;
    private final PersonalTaskService tasks;
    private final UserDirectory users;
    private final JdbcTemplate jdbc;
    private final AppClock clock;

    public AssistantService(AssistantModel model, AiUsage usage, AssistantToolbox toolbox,
                            TransactionService transactions, PersonalTaskService tasks, UserDirectory users,
                            JdbcTemplate jdbc, AppClock clock) {
        this.model = model;
        this.usage = usage;
        this.toolbox = toolbox;
        this.transactions = transactions;
        this.tasks = tasks;
        this.users = users;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record ChatRequest(@NotBlank @Size(max = 1000) String message) {
    }

    public record ActionDto(UUID id, String kind, String summary, String status, UUID resultId) {
    }

    public record MessageDto(UUID id, String role, String content, String source, List<String> tools,
                             Instant createdAt, List<ActionDto> actions) {
    }

    public record UsageDto(boolean aiEnabled, int used, int limit, int cached) {
    }

    public record Conversation(List<MessageDto> messages, UsageDto usage, List<String> suggestions) {
    }

    public record ChatReply(MessageDto reply, UsageDto usage) {
    }

    static final List<String> SUGGESTIONS = List.of(
            "Can I afford headphones for Rs. 8,500?",
            "How much did I spend this week?",
            "How much can I spend today?",
            "When am I free tomorrow for 2 hours?",
            "What is due this week?",
            "Add expense Rs. 450 for lunch");

    // ------------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public Conversation conversation(UUID userId) {
        List<MessageDto> msgs = jdbc.query("""
                select id, role, content, source, tools::text, created_at from (
                    select * from assistant_messages where user_id = ? order by created_at desc limit 60) m
                order by created_at""", (rs, i) -> new MessageDto(rs.getObject(1, UUID.class), rs.getString(2),
                rs.getString(3), rs.getString(4), strings(rs.getString(5)), rs.getTimestamp(6).toInstant(),
                new ArrayList<>()), userId);
        Map<UUID, MessageDto> byId = new java.util.HashMap<>();
        msgs.forEach(m -> byId.put(m.id(), m));
        jdbc.query("""
                select id, message_id, kind, summary, status, result_id from assistant_actions
                where user_id = ? and message_id is not null order by created_at""", rs -> {
            MessageDto m = byId.get(rs.getObject(2, UUID.class));
            if (m != null) {
                m.actions().add(new ActionDto(rs.getObject(1, UUID.class), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getObject(6, UUID.class)));
            }
        }, userId);
        return new Conversation(msgs, usage(userId), SUGGESTIONS);
    }

    public UsageDto usage(UUID userId) {
        AiUsage.Today t = usage.today(userId);
        return new UsageDto(model.enabled(), t.used(), t.limit(), t.cached());
    }

    // ------------------------------------------------------------------ chatting

    public ChatReply chat(UUID userId, String message) {
        return chat(userId, message, part -> { });
    }

    /** @param onText gets the answer in parts while the model writes it (E27-02); the reply has the final text */
    public ChatReply chat(UUID userId, String message, Consumer<String> onText) {
        String text = message == null ? "" : message.strip();
        if (text.isEmpty() || text.length() > 1000) {
            throw new BadRequestException("MESSAGE_LENGTH", "Write a message of 1 to 1000 characters.");
        }
        List<Message> history = history(userId);
        save(userId, "USER", text, null, List.of());

        UserTools tools = toolbox.forUser(userId);
        String source = "RULES";
        String answer = null;
        String note = "";
        if (model.enabled()) {
            String key = AiUsage.key(userId, "assistant-2", clock.today().toString(), text.toLowerCase(Locale.ROOT));
            boolean reusable = history.isEmpty() || isStandalone(text);
            Optional<String> saved = reusable ? savedAnswer(userId, key, tools) : Optional.empty();
            if (saved.isPresent()) {
                source = "CACHE";
                answer = saved.get();
            } else if (!usage.tryAcquire(userId)) {
                source = "LIMIT";
                note = "\n\n(You have used today's AI answers, so this one comes from DayOra's built-in rules.)";
            } else {
                tools = toolbox.forUser(userId);
                answer = model.ask(names(userId), history, text, tools, onText).orElse(null);
                AnthropicLlmGateway.count("assistant", answer != null);
                if (answer != null) {
                    source = "AI";
                    if (reusable && tools.proposals().isEmpty()) {
                        usage.store(userId, key, json(new SavedAnswer(answer, tools.calls())));
                    }
                }
            }
        }
        if (answer == null) {
            tools = toolbox.forUser(userId); // forget what a failed model call proposed
            answer = RuleAssistant.answer(text, tools, clock.today()) + note;
        }
        UUID id = save(userId, "ASSISTANT", answer, source, tools.used());
        List<ActionDto> actions = new ArrayList<>();
        for (UserTools.Proposal p : tools.proposals()) {
            UUID actionId = jdbc.queryForObject("""
                    insert into assistant_actions (user_id, message_id, kind, payload, summary)
                    values (?, ?, ?, ?::jsonb, ?) returning id""", UUID.class, userId, id, p.kind(), json(p.payload()),
                    p.summary());
            actions.add(new ActionDto(actionId, p.kind(), p.summary(), "PENDING", null));
        }
        return new ChatReply(new MessageDto(id, "ASSISTANT", answer, source, tools.used(), clock.now(), actions),
                usage(userId));
    }

    /** An answer and the facts it was written from. */
    private record SavedAnswer(String answer, List<UserTools.Call> calls) {
    }

    /** The answer given earlier to the same question, unless one of the facts behind it has changed since. */
    private Optional<String> savedAnswer(UUID userId, String key, UserTools tools) {
        return usage.cached(userId, key, reply -> {
            try {
                SavedAnswer s = JSON.readValue(reply, SavedAnswer.class);
                return tools.stillTrue(s.calls()) ? Optional.of(s.answer()) : Optional.empty();
            } catch (JsonProcessingException e) {
                return Optional.empty();
            }
        });
    }

    /** A question that does not depend on the turns before it, so a cached answer is safe. */
    private static boolean isStandalone(String text) {
        return !text.toLowerCase(Locale.ROOT).matches(".*\\b(it|that|this|them|those|again|instead|also)\\b.*");
    }

    private List<String> names(UUID userId) {
        return users.summaries(List.of(userId)).values().stream().findFirst().map(u -> {
            List<String> n = new ArrayList<>();
            if (u.name() != null && !u.name().isBlank()) {
                n.add(u.name().strip());
                Collections.addAll(n, u.name().strip().split("\\s+"));
            }
            if (u.email() != null) {
                n.add(u.email().split("@")[0]);
            }
            return n;
        }).orElse(List.of());
    }

    private List<Message> history(UUID userId) {
        List<Message> out = jdbc.query("""
                select role, content from assistant_messages where user_id = ? and created_at > ?
                order by created_at desc limit ?""", (rs, i) -> "USER".equals(rs.getString(1))
                ? (Message) new UserMessage(rs.getString(2)) : new AssistantMessage(rs.getString(2)),
                userId, Timestamp.from(clock.now().minusSeconds(6 * 3600)), HISTORY_TURNS);
        Collections.reverse(out);
        return out;
    }

    private UUID save(UUID userId, String role, String content, String source, List<String> tools) {
        return jdbc.queryForObject("""
                insert into assistant_messages (user_id, role, content, source, tools, created_at)
                values (?, ?, ?, ?, ?::jsonb, ?) returning id""", UUID.class, userId, role, content, source, json(tools),
                Timestamp.from(clock.now()));
    }

    @Transactional
    public void clear(UUID userId) {
        jdbc.update("delete from assistant_messages where user_id = ?", userId);
        jdbc.update("update assistant_actions set status = 'CANCELLED', decided_at = now() "
                + "where user_id = ? and status = 'PENDING'", userId);
    }

    // ------------------------------------------------------------------ confirming proposed changes (E27-03)

    @Transactional
    public ActionDto decide(UUID userId, UUID actionId, boolean confirm) {
        List<Object[]> rows = jdbc.query("""
                select kind, payload::text, summary, status from assistant_actions
                where id = ? and user_id = ? for update""", (rs, i) -> new Object[]{rs.getString(1), rs.getString(2),
                rs.getString(3), rs.getString(4)}, actionId, userId);
        if (rows.isEmpty()) {
            throw new NotFoundException("Proposed change");
        }
        Object[] a = rows.get(0);
        if (!"PENDING".equals(a[3])) {
            throw new BadRequestException("ACTION_DECIDED", "This change was already " + ((String) a[3]).toLowerCase(Locale.ROOT) + ".");
        }
        UUID result = null;
        if (confirm) {
            JsonNode p = read((String) a[1]);
            result = switch ((String) a[0]) {
                case "ADD_EXPENSE" -> addExpense(userId, p);
                case "ADD_TASK" -> tasks.create(userId, new PersonalTaskService.TaskRequest(p.path("title").asText(),
                        "Added by the DayOra assistant", PersonalTask.Category.OTHER,
                        p.path("dueDate").isTextual() ? LocalDate.parse(p.path("dueDate").asText()) : null,
                        null, null, null)).id();
                default -> throw new BadRequestException("ACTION_KIND", "Unknown change");
            };
        }
        String status = confirm ? "DONE" : "CANCELLED";
        jdbc.update("update assistant_actions set status = ?, result_id = ?, decided_at = ? where id = ?", status,
                result, Timestamp.from(clock.now()), actionId);
        return new ActionDto(actionId, (String) a[0], (String) a[2], status, result);
    }

    private UUID addExpense(UUID userId, JsonNode p) {
        UUID category = p.path("categoryId").isTextual() ? UUID.fromString(p.path("categoryId").asText()) : null;
        if (category == null) {
            var c = toolbox.category(userId, null);
            category = c == null ? null : c.getId();
        }
        return transactions.create(userId, new TransactionRequest(Transaction.Type.EXPENSE,
                new BigDecimal(p.path("amount").asText()), null, null, category, null, null, clock.now(),
                p.path("note").isTextual() ? p.path("note").asText() : "Added by the DayOra assistant", null)).id();
    }

    private static String json(Object o) {
        try {
            return JSON.writeValueAsString(o);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static JsonNode read(String s) {
        try {
            return JSON.readTree(s);
        } catch (Exception e) {
            throw new BadRequestException("ACTION_PAYLOAD", "This change cannot be read");
        }
    }

    private static List<String> strings(String s) {
        try {
            return s == null ? List.of() : JSON.readValue(s, new TypeReference<List<String>>() { });
        } catch (Exception e) {
            return List.of();
        }
    }
}
