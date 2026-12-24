package com.dayora.study.material;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.FakeS3;
import com.dayora.support.OfficeFiles;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E12-01: upload, list, preview / download and delete lecture materials. */
class MaterialIT extends AbstractIntegrationTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    software.amazon.awssdk.services.s3.S3Client s3;

    private static final String PPTX = "application/vnd.openxmlformats-officedocument.presentationml.presentation";
    private TestUser user;
    private String moduleId;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        String sem = call(post("/api/semesters"), Map.of("name", "S1", "startDate", LocalDate.now().minusWeeks(2)
                .toString(), "endDate", LocalDate.now().plusWeeks(10).toString()), 201).get("id").asText();
        moduleId = call(post("/api/modules"), Map.of("semesterId", sem, "code", "SE2020", "name", "Architecture",
                "credits", 3), 201).get("id").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    @Test
    void uploadListLinkAndDelete() throws Exception {
        String base = "/api/modules/" + moduleId + "/materials";
        // Slides up to 25 MB are accepted (the default upload limit is only 5 MB, images and PDF).
        JsonNode upload = call(post(base + "/upload-url"), Map.of("fileName", "Week 3 Patterns.pptx",
                "contentType", PPTX, "size", 12 * 1024 * 1024), 200);
        String key = upload.get("key").asText();
        assertThat(key).contains("/materials/").startsWith("users/" + user.id());
        assertThat(upload.get("method").asText()).isEqualTo("PUT");

        call(post(base + "/upload-url"), Map.of("fileName", "big.pdf", "contentType", "application/pdf",
                "size", 30L * 1024 * 1024), 400);
        JsonNode badType = call(post(base + "/upload-url"), Map.of("fileName", "x.zip", "contentType",
                "application/zip", "size", 100), 400);
        assertThat(badType.get("code").asText()).isEqualTo("FILE_TYPE_NOT_ALLOWED");

        Map<String, Object> create = new HashMap<>(Map.of("key", key, "fileName", "Week 3 Patterns.pptx",
                "contentType", PPTX, "size", 12 * 1024 * 1024, "weekNo", 3));
        new FakeS3(s3).put(key, OfficeFiles.pptx("Patterns"));
        JsonNode material = call(post(base), create, 201);
        assertThat(material.get("title").asText()).isEqualTo("Week 3 Patterns");
        assertThat(material.get("kind").asText()).isEqualTo("SLIDES");
        assertThat(material.get("previewable").asBoolean()).isFalse();
        call(post(base), create, 409);

        String id = material.get("id").asText();
        assertThat(call(get("/api/materials?moduleId=" + moduleId), null, 200)).hasSize(1);
        assertThat(call(get("/api/materials/" + id + "/link"), null, 200).get("url").asText())
                .contains(user.id().toString()).contains("X-Amz-Signature");
        JsonNode renamed = call(put("/api/materials/" + id), Map.of("title", "Design patterns", "weekNo", 4), 200);
        assertThat(renamed.get("weekNo").asInt()).isEqualTo(4);

        JsonNode detail = call(get("/api/modules/" + moduleId), null, 200);
        assertThat(detail.get("summary").findValuesAsText("value")).contains("1 file");

        call(delete("/api/materials/" + id), null, 204);
        assertThat(call(get("/api/materials"), null, 200)).isEmpty();
    }

    @Test
    void cannotRegisterSomeoneElsesFile() throws Exception {
        String key = call(post("/api/modules/" + moduleId + "/materials/upload-url"), Map.of("fileName", "a.pdf",
                "contentType", "application/pdf", "size", 1000), 200).get("key").asText();
        String myModule = moduleId;
        setUp();
        call(post("/api/modules/" + moduleId + "/materials"), Map.of("key", key, "fileName", "a.pdf",
                "contentType", "application/pdf", "size", 1000), 404);
        assertThat(call(get("/api/materials?moduleId=" + myModule), null, 200)).isEmpty();
    }
}
