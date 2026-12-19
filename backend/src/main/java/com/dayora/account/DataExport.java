package com.dayora.account;

import com.dayora.common.time.AppClock;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Everything DayOra stores about a user, as JSON or CSV (E29-03). Tables are found through their {@code user_id} column,
 * so data of features added later is exported without changing this class.
 */
@Service
public class DataExport {

    /** Login secrets and technical records: useless to the user and unsafe in a downloaded file. */
    private static final Set<String> SKIP = Set.of("refresh_tokens", "password_reset_tokens", "push_subscriptions",
            "sync_receipts", "group_members", "shared_expense_shares");

    /** Data reached in another way than through {@code user_id}. */
    private static final Map<String, String> MORE = Map.of(
            "expense_groups", "t.id in (select group_id from group_members where user_id = ?)",
            "shared_expenses", "t.id in (select shared_expense_id from shared_expense_shares where user_id = ?)",
            "my_shares_of_shared_expenses", "t.user_id = ?",
            "settlements", "? in (t.from_user, t.to_user)",
            "work_task_tags", "t.task_id in (select id from work_tasks where user_id = ?)");

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final AppClock clock;

    public DataExport(JdbcTemplate jdbc, ObjectMapper json, AppClock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ObjectNode collect(UUID userId) {
        ObjectNode out = json.createObjectNode();
        out.put("exportedAt", clock.now().toString());
        ArrayNode account = rows("users", "t.id = ?", userId);
        account.forEach(u -> ((ObjectNode) u).remove(List.of("password_hash", "enabled")));
        out.set("account", account);
        List<String> tables = jdbc.queryForList("""
                select c.table_name from information_schema.columns c
                join information_schema.tables t on t.table_schema = c.table_schema and t.table_name = c.table_name
                where c.table_schema = 'public' and c.column_name = 'user_id' and t.table_type = 'BASE TABLE'
                order by c.table_name""", String.class);
        tables.stream().filter(t -> !SKIP.contains(t)).forEach(t -> add(out, t, rows(t, "t.user_id = ?", userId)));
        MORE.forEach((name, where) ->
                add(out, name, rows(name.startsWith("my_shares") ? "shared_expense_shares" : name, where, userId)));
        return out;
    }

    private static void add(ObjectNode out, String name, ArrayNode rows) {
        if (!rows.isEmpty()) {
            out.set(name, rows);
        }
    }

    /** {@code table} comes from the database catalogue or a constant, never from the request. */
    private ArrayNode rows(String table, String where, UUID userId) {
        ArrayNode out = json.createArrayNode();
        jdbc.query("select to_jsonb(t)::text from \"" + table + "\" t where " + where, rs -> {
            try {
                ObjectNode row = (ObjectNode) json.readTree(rs.getString(1));
                row.remove(List.of("user_id", "embedding"));
                out.add(row);
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException(ex);
            }
        }, userId);
        return out;
    }

    /** A zip with one CSV file per kind of data. */
    public byte[] csvZip(ObjectNode data) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, JsonNode> e : data.properties()) {
                if (e.getValue() instanceof ArrayNode rows) {
                    zip.putNextEntry(new ZipEntry(e.getKey() + ".csv"));
                    zip.write(csv(rows).getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return bytes.toByteArray();
    }

    static String csv(ArrayNode rows) {
        Set<String> columns = new LinkedHashSet<>();
        rows.forEach(r -> r.fieldNames().forEachRemaining(columns::add));
        List<String> lines = new ArrayList<>();
        // the byte order mark makes Excel read Sinhala and Tamil text correctly
        lines.add("\uFEFF" + columns.stream().map(DataExport::cell).collect(Collectors.joining(",")));
        for (JsonNode r : rows) {
            lines.add(columns.stream().map(c -> r.path(c)).map(v -> v.isNull() || v.isMissingNode() ? ""
                    : v.isNumber() || v.isBoolean() ? v.asText() : cell(v.isTextual() ? v.asText() : v.toString()))
                    .collect(Collectors.joining(",")));
        }
        return String.join("\r\n", lines) + "\r\n";
    }

    /** Text that a spreadsheet would run as a formula gets a leading apostrophe (OWASP CSV injection). */
    static String cell(String s) {
        String safe = !s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0 ? "'" + s : s;
        return safe.matches("(?s).*[\",\r\n].*") ? "\"" + safe.replace("\"", "\"\"") + "\"" : safe;
    }
}
