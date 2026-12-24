package com.dayora.ai;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.FakeClaude;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.zaxxer.hikari.HikariDataSource;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** AI features share one gateway: they count against the daily limit and never hold a database connection. */
class AiFeaturesIT extends AbstractIntegrationTest {

    private static final FakeClaude CLAUDE = new FakeClaude();

    @DynamicPropertySource
    static void model(DynamicPropertyRegistry r) {
        r.add("dayora.ai.anthropic-api-key", () -> "test-key");
        r.add("dayora.ai.base-url", CLAUDE::url);
    }

    @Autowired
    DataSource dataSource;

    @Test
    void readingAnExpenseCountsAndLeavesTheDatabaseFree() throws Exception {
        TestUser user = TestUsers.register(mvc);
        CLAUDE.saysSlowly("{\"type\":\"EXPENSE\",\"amount\":450,\"category\":null,\"description\":\"lunch\"}", 1500);
        CompletableFuture<JsonNode> answer = CompletableFuture.supplyAsync(() -> {
            try {
                return TestUsers.read(mvc.perform(user.auth(post("/api/smart-entry/parse"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of("text", "lunch for four fifty")))).andReturn().getResponse()
                        .getContentAsString());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (CLAUDE.requests().isEmpty() && System.nanoTime() < until) {
            Thread.sleep(20);
        }
        Thread.sleep(300);
        assertThat(dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean().getActiveConnections())
                .as("connections in use while the model works").isZero();
        assertThat(answer.get(20, TimeUnit.SECONDS).toString()).contains("450");
        JsonNode usage = TestUsers.read(mvc.perform(user.auth(get("/api/assistant"))).andReturn().getResponse()
                .getContentAsString()).get("usage");
        assertThat(usage.get("used").asInt()).isEqualTo(1);
    }
}
