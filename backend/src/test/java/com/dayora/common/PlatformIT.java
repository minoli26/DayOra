package com.dayora.common;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E00-02 / E00-04 / E00-06: the app starts, Flyway runs, health is public, errors use the standard body. */
class PlatformIT extends AbstractIntegrationTest {

    @Test
    void healthEndpointReturns200() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void actuatorHealthIsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void protectedEndpointWithoutTokenReturnsStandardError() throws Exception {
        mvc.perform(get("/api/files/download-url").param("key", "x"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/files/download-url"));
    }

    @Test
    void securityHeadersArePresent() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void openApiDocsAreGenerated() throws Exception {
        String docs = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("DayOra API"))
                .andReturn().getResponse().getContentAsString();
        // types with the same simple name in two modules stay apart
        JsonNode schemas = TestUsers.read(docs).at("/components/schemas");
        assertThat(schemas.at("/PersonalTaskService.TaskRequest/properties").has("reminderMinutes")).isTrue();
        assertThat(schemas.at("/WorkTaskService.TaskRequest/properties").has("projectId")).isTrue();
        // docs/api/openapi.json is a copy of this file
        Files.writeString(Path.of("target", "openapi.json"), docs);
    }
}
