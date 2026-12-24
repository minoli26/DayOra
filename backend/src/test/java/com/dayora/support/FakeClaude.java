package com.dayora.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;

/**
 * A local stand-in for the Claude Messages API, so tests use the real client code (requests, streaming, tool calls)
 * without a key or a network. Every reply starts with a thinking part, as current models send. Replies are used in the
 * order they were added.
 */
public final class FakeClaude implements AutoCloseable {

    private record Reply(int status, String text, String tool, Map<String, Object> input, long delayMillis) {
    }

    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpServer server;
    private final ConcurrentLinkedQueue<Reply> replies = new ConcurrentLinkedQueue<>();
    private final List<JsonNode> requests = Collections.synchronizedList(new ArrayList<>());

    public FakeClaude() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", this::answer);
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public FakeClaude says(String text) {
        replies.add(new Reply(200, text, null, null, 0));
        return this;
    }

    public FakeClaude saysSlowly(String text, long millis) {
        replies.add(new Reply(200, text, null, null, millis));
        return this;
    }

    public FakeClaude calls(String tool, Map<String, Object> input) {
        replies.add(new Reply(200, null, tool, input, 0));
        return this;
    }

    public FakeClaude fails(int status) {
        replies.add(new Reply(status, null, null, null, 0));
        return this;
    }

    /** The bodies received so far. */
    public List<JsonNode> requests() {
        return List.copyOf(requests);
    }

    public void reset() {
        replies.clear();
        requests.clear();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void answer(HttpExchange ex) throws IOException {
        try (ex) {
            JsonNode body = JSON.readTree(ex.getRequestBody());
            requests.add(body);
            Reply r = replies.poll();
            if (r == null) {
                r = new Reply(500, null, null, null, 0);
            }
            if (r.delayMillis() > 0) {
                Thread.sleep(r.delayMillis());
            }
            if (r.status() != 200) {
                send(ex, r.status(), "application/json", JSON.writeValueAsString(Map.of("type", "error", "error",
                        Map.of("type", r.status() == 529 ? "overloaded_error" : "api_error", "message", "try later"))));
            } else if (body.path("stream").asBoolean()) {
                send(ex, 200, "text/event-stream", stream(r, "msg_" + requests.size()));
            } else {
                send(ex, 200, "application/json", whole(r, "msg_" + requests.size()));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", type);
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
    }

    private static String whole(Reply r, String id) throws IOException {
        Map<String, Object> thinking = Map.of("type", "thinking", "thinking", "", "signature", "sig");
        Map<String, Object> content = r.tool() == null ? Map.of("type", "text", "text", r.text())
                : Map.of("type", "tool_use", "id", "toolu_" + id, "name", r.tool(), "input", r.input());
        return JSON.writeValueAsString(Map.of("id", id, "type", "message", "role", "assistant", "model", "test",
                "content", List.of(thinking, content), "stop_reason", r.tool() == null ? "end_turn" : "tool_use",
                "usage", Map.of("input_tokens", 10, "output_tokens", 20)));
    }

    private static String stream(Reply r, String id) throws IOException {
        StringBuilder s = new StringBuilder();
        event(s, "message_start", Map.of("message", Map.of("id", id, "type", "message", "role", "assistant", "model",
                "test", "content", List.of(), "usage", Map.of("input_tokens", 10, "output_tokens", 1))));
        event(s, "content_block_start", Map.of("index", 0, "content_block",
                Map.of("type", "thinking", "thinking", "", "signature", "")));
        event(s, "content_block_delta", Map.of("index", 0, "delta", Map.of("type", "signature_delta", "signature", "sig")));
        event(s, "content_block_stop", Map.of("index", 0));
        if (r.tool() == null) {
            event(s, "content_block_start", Map.of("index", 1, "content_block", Map.of("type", "text", "text", "")));
            for (String word : r.text().split("(?<= )")) {
                event(s, "content_block_delta", Map.of("index", 1, "delta", Map.of("type", "text_delta", "text", word)));
            }
        } else {
            event(s, "content_block_start", Map.of("index", 1, "content_block",
                    Map.of("type", "tool_use", "id", "toolu_" + id, "name", r.tool(), "input", Map.of())));
            event(s, "content_block_delta", Map.of("index", 1, "delta",
                    Map.of("type", "input_json_delta", "partial_json", JSON.writeValueAsString(r.input()))));
        }
        event(s, "content_block_stop", Map.of("index", 1));
        event(s, "message_delta", Map.of("delta", Map.of("stop_reason", r.tool() == null ? "end_turn" : "tool_use"),
                "usage", Map.of("output_tokens", 20)));
        event(s, "message_stop", Map.of());
        return s.toString();
    }

    private static void event(StringBuilder s, String type, Map<String, Object> fields) throws IOException {
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("type", type);
        data.putAll(fields);
        s.append("event: ").append(type).append("\ndata: ").append(JSON.writeValueAsString(data)).append("\n\n");
    }
}
