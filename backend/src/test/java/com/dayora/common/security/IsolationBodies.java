package com.dayora.common.security;

import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.method.HandlerMethod;

/** Request bodies and missing rows for {@link IsolationIT}. */
final class IsolationBodies {

    private IsolationBodies() {
    }

    /** A plausible body made from the type the endpoint reads, so that validation does not stop the call before ownership. */
    static Object of(HandlerMethod method) {
        for (Parameter p : method.getMethod().getParameters()) {
            if (p.isAnnotationPresent(RequestBody.class)) {
                return value(p.getName(), p.getParameterizedType());
            }
        }
        return Map.of();
    }

    private static Object value(String name, Type type) {
        if (type instanceof ParameterizedType t) {
            Class<?> raw = (Class<?>) t.getRawType();
            if (Collection.class.isAssignableFrom(raw)) {
                return List.of(value(name, t.getActualTypeArguments()[0]));
            }
            return Map.of();
        }
        Class<?> c = (Class<?>) type;
        String n = name.toLowerCase();
        boolean end = n.startsWith("end") || n.startsWith("to") || n.contains("until") || n.endsWith("end");
        if (c.isRecord()) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (RecordComponent r : c.getRecordComponents()) {
                out.put(r.getName(), value(r.getName(), r.getGenericType()));
            }
            return out;
        }
        if (c.isEnum()) {
            return ((Enum<?>) c.getEnumConstants()[0]).name();
        }
        if (c == String.class) {
            return n.contains("email") ? "someone@example.com" : n.equals("link") ? "https://example.com"
                    : n.equals("letter") ? "A" : n.equals("reminderoffsets") ? "3,1"
                    : n.contains("color") || n.contains("colour") ? "#112233"
                    : n.contains("time") ? (end ? "11:00" : "09:00") : n.contains("month") ? "2026-10" : "taken";
        }
        if (c == LocalDate.class) {
            return LocalDate.now().plusDays(end ? 9 : 2).toString();
        }
        if (c == LocalTime.class) {
            return end ? "11:00" : "09:00";
        }
        if (c == Instant.class) {
            return Instant.now().truncatedTo(ChronoUnit.SECONDS).plus(end ? 27 : 25, ChronoUnit.HOURS).toString();
        }
        if (c == UUID.class) {
            return UUID.randomUUID().toString();
        }
        if (c == boolean.class || c == Boolean.class) {
            return true;
        }
        if (c == BigDecimal.class || Number.class.isAssignableFrom(c) || c.isPrimitive()) {
            return n.contains("minute") ? 30 : 2;
        }
        return null;
    }

    /** One row for every kind of record the demo data does not have. */
    static void addMissing(JdbcTemplate jdbc, UUID a) {
        UUID category = jdbc.queryForObject("select id from categories where user_id = ? limit 1", UUID.class, a);
        UUID module = jdbc.queryForObject("select id from study_modules where user_id = ? limit 1", UUID.class, a);
        jdbc.update("insert into favourites (user_id, label, amount, category_id) values (?, 'Tea', 50, ?)", a, category);
        UUID list = id(jdbc, "insert into personal_lists (user_id, name) values (?, 'Packing') returning id", a);
        jdbc.update("insert into personal_list_items (user_id, list_id, text) values (?, ?, 'Socks')", a, list);
        jdbc.update("""
                insert into lecture_materials (user_id, module_id, title, kind, file_key, file_name, content_type, size_bytes)
                values (?, ?, 'Week 1', 'PDF', ?, 'week1.pdf', 'application/pdf', 10)""", a, module, a + "/materials/week1.pdf");
        UUID quiz = id(jdbc, """
                insert into quizzes (user_id, module_id, title, difficulty, generated_by, question_count)
                values (?, ?, 'Quiz', 'EASY', 'LOCAL', 1) returning id""", a, module);
        UUID question = id(jdbc, """
                insert into quiz_questions (user_id, quiz_id, seq, kind, prompt, answer, topic)
                values (?, ?, 1, 'SHORT', 'What is a key?', 'An identifier', 'Keys') returning id""", a, quiz);
        UUID attempt = id(jdbc, """
                insert into quiz_attempts (user_id, quiz_id, module_id, correct, total, score, completed_at)
                values (?, ?, ?, 1, 1, 100, now()) returning id""", a, quiz, module);
        jdbc.update("""
                insert into quiz_answers (user_id, attempt_id, question_id, given, correct, marked_by)
                values (?, ?, ?, 'An identifier', true, 'KEYWORDS')""", a, attempt, question);
        jdbc.update("""
                insert into reminders (user_id, item_id, title, offset_minutes, event_at, fire_at)
                values (?, 'x', 'Exam', 60, now() + interval '9 day', now() + interval '8 day')""", a);
        UUID message = id(jdbc, "insert into assistant_messages (user_id, role, content) values (?, 'ASSISTANT', 'Add it?') returning id", a);
        jdbc.update("""
                insert into assistant_actions (user_id, message_id, kind, payload, summary)
                values (?, ?, 'ADD_TASK', '{"title":"Call home"}', 'Add a task')""", a, message);
        UUID group = id(jdbc, "insert into expense_groups (name, created_by) values ('Annex', ?) returning id", a);
        jdbc.update("""
                insert into group_members (group_id, user_id, invited_email, status, joined_at)
                values (?, ?, 'owner@example.com', 'ACTIVE', now())""", group, a);
        jdbc.update("""
                insert into shared_expenses (group_id, paid_by, description, amount, expense_date, split_type, created_by)
                values (?, ?, 'Gas', 3000, current_date, 'EQUAL', ?)""", group, a, a);
    }

    private static UUID id(JdbcTemplate jdbc, String sql, Object... args) {
        return jdbc.queryForObject(sql, UUID.class, args);
    }
}
