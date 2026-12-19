package com.dayora.sync;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** E28-04 end to end: every change is applied exactly once and conflicts are reported. */
class SyncIT extends AbstractIntegrationTest {

    private TestUser user;
    private String category;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        category = null;
        for (JsonNode c : call(get("/api/categories"), null, 200)) {
            if (category == null && !c.get("children").isEmpty()) {
                category = c.get("children").get(0).get("id").asText();
            }
        }
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        var res = mvc.perform(user.auth(req)).andReturn().getResponse();
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(expected);
        return res.getContentAsString().isBlank() ? null : TestUsers.read(res.getContentAsString());
    }

    private Map<String, Object> expense(int amount) {
        return Map.of("type", "EXPENSE", "amount", amount, "categoryId", category);
    }

    private static Map<String, Object> change(UUID id, String kind, String tx, Instant changed, Instant base, Object data) {
        Map<String, Object> m = new HashMap<>(Map.of("clientId", id, "kind", kind, "changedAt", changed.toString()));
        m.put("transactionId", tx);
        m.put("baseAt", base == null ? null : base.toString());
        m.put("transaction", data);
        return m;
    }

    private JsonNode sync(Instant sentAt, Object... changes) throws Exception {
        return call(post("/api/sync/transactions"), Map.of("sentAt", sentAt.toString(), "changes", List.of(changes)), 200);
    }

    private int count() throws Exception {
        return call(get("/api/transactions"), null, 200).get("totalItems").asInt();
    }

    @Test
    void sendingTheSameChangesTwiceAppliesThemOnce() throws Exception {
        Instant now = Instant.now();
        Object a = change(UUID.randomUUID(), "CREATE", null, now, null, expense(250));
        Object b = change(UUID.randomUUID(), "CREATE", null, now, null, expense(300));
        JsonNode first = sync(now, a, b);
        JsonNode second = sync(now, a, b);
        assertThat(first).hasSize(2);
        assertThat(second).isEqualTo(first);
        assertThat(count()).isEqualTo(2);
    }

    @Test
    void aBadEntryDoesNotBlockTheOthersAndCanBeSentAgain() throws Exception {
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();
        JsonNode r = sync(now, change(id, "CREATE", null, now, null, expense(-5)),
                change(UUID.randomUUID(), "CREATE", null, now, null, expense(300)));
        assertThat(r.get(0).get("outcome").asText()).isEqualTo("REJECTED");
        assertThat(r.get(0).get("message").asText()).contains("amount must be greater than 0");
        assertThat(r.get(1).get("outcome").asText()).isEqualTo("APPLIED");
        assertThat(sync(now, change(id, "CREATE", null, now, null, expense(5))).get(0).get("outcome").asText()).isEqualTo("APPLIED");
        assertThat(count()).isEqualTo(2);
    }

    @Test
    void conflictsAreResolvedByTimeEvenWithAWrongDeviceClock() throws Exception {
        Instant before = Instant.now().minusSeconds(3600);
        String id = call(post("/api/transactions"), expense(100), 201).get("id").asText();
        // changed on the phone an hour ago, on the server just now
        JsonNode r = sync(Instant.now(), change(UUID.randomUUID(), "UPDATE", id, before, before, expense(200)));
        assertThat(r.get(0).get("outcome").asText()).isEqualTo("KEPT_SERVER");
        assertThat(call(get("/api/transactions/" + id), null, 200).get("amount").asDouble()).isEqualTo(100);

        // the phone's clock is two hours slow, but this change really is the latest
        Thread.sleep(50);
        Instant slow = Instant.now().minusSeconds(7200);
        r = sync(slow, change(UUID.randomUUID(), "UPDATE", id, slow, slow.minusSeconds(60), expense(200)));
        assertThat(r.get(0).get("outcome").asText()).isEqualTo("REPLACED_NEWER");
        assertThat(call(get("/api/transactions/" + id), null, 200).get("amount").asDouble()).isEqualTo(200);

        r = sync(Instant.now(), change(UUID.randomUUID(), "DELETE", id, Instant.now(), null, null));
        assertThat(r.get(0).get("outcome").asText()).isEqualTo("APPLIED");
        r = sync(Instant.now(), change(UUID.randomUUID(), "UPDATE", id, Instant.now(), null, expense(1)));
        assertThat(r.get(0).get("outcome").asText()).isEqualTo("GONE");
    }

    @Test
    void aRetriedAddReturnsTheFirstResultEvenInParallel() throws Exception {
        UUID id = UUID.randomUUID();
        Callable<String> add = () -> call(post("/api/transactions?clientId=" + id), expense(450), 201).get("id").asText();
        try (var pool = Executors.newFixedThreadPool(4)) {
            var ids = pool.invokeAll(List.of(add, add, add, add)).stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).distinct().toList();
            assertThat(ids).hasSize(1);
        }
        assertThat(count()).isEqualTo(1);
        // the same id from the offline queue is recognised as well
        sync(Instant.now(), change(id, "CREATE", null, Instant.now(), null, expense(450)));
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void nobodyCanChangeAnotherUsersTransaction() throws Exception {
        String id = call(post("/api/transactions"), expense(100), 201).get("id").asText();
        TestUser owner = user;
        user = TestUsers.register(mvc);
        JsonNode r = sync(Instant.now(), change(UUID.randomUUID(), "UPDATE", id, Instant.now(), null, expense(1)));
        assertThat(r.get(0).get("outcome").asText()).isEqualTo("GONE");
        user = owner;
        assertThat(call(get("/api/transactions/" + id), null, 200).get("amount").asDouble()).isEqualTo(100);
        call(put("/api/transactions/" + id), expense(120), 200);
    }
}
