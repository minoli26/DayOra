package com.dayora.common.storage;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.FakeS3;
import com.dayora.support.OfficeFiles;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.services.s3.S3Client;

/** Uploaded files: real content decides the type, and stored files go exactly when the last row using them goes. */
class StoredFilesIT extends AbstractIntegrationTest {

    @MockitoBean
    S3Client s3;
    @Autowired
    DeletedFiles deletedFiles;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    PlatformTransactionManager tx;

    private FakeS3 files;
    private TestUser user;
    private String semester;
    private String module;

    @BeforeEach
    void setUp() throws Exception {
        files = new FakeS3(s3);
        user = TestUsers.register(mvc);
        semester = call(post("/api/semesters"), Map.of("name", "S1", "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusWeeks(10).toString()), 201).get("id").asText();
        module = call(post("/api/modules"), Map.of("semesterId", semester, "code", "IT1", "name", "Databases",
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

    private String key(String folder, String name) {
        return "users/" + user.id() + "/" + folder + "/" + name;
    }

    private JsonNode material(String key, String contentType, int expected) throws Exception {
        return call(post("/api/modules/" + module + "/materials"), Map.of("key", key, "fileName", "Lecture",
                "contentType", contentType, "size", 100), expected);
    }

    @Test
    void theContentDecidesNotTheClaimedType() throws Exception {
        String pdf = key("materials", "a.pdf");
        assertThat(material(pdf, "application/pdf", 400).get("code").asText()).isEqualTo("FILE_MISSING");
        files.put(pdf, "MZ this is a program".getBytes());
        assertThat(material(pdf, "application/pdf", 400).get("code").asText()).isEqualTo("FILE_TYPE_NOT_ALLOWED");
        files.put(pdf, "%PDF-1.7\n1 0 obj".getBytes());
        material(pdf, "application/pdf", 201);

        String receipt = key("receipts", "r.png");
        files.put(receipt, FakeS3.PNG);
        assertThat(material(receipt, "image/png", 400).get("code").asText()).as("a file of another feature")
                .isEqualTo("INVALID_KEY");
    }

    @Test
    void officeFilesAreAccepted() throws Exception {
        String word = key("materials", "a.docx");
        files.put(word, OfficeFiles.docx("Normal forms"));
        material(word, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", 201);
        String slides = key("materials", "b.pptx");
        files.put(slides, OfficeFiles.pptx("Normal forms"));
        material(slides, "application/vnd.openxmlformats-officedocument.presentationml.presentation", 201);
    }

    @Test
    void deletingAModuleOrSemesterRemovesItsFiles() throws Exception {
        String notes = key("materials", "a.png");
        files.put(notes, FakeS3.PNG);
        material(notes, "image/png", 201);
        String deck = call(post("/api/decks"), Map.of("name", "Deck", "moduleId", module), 201).get("id").asText();
        String card = call(post("/api/decks/" + deck + "/cards"), Map.of("front", "a", "back", "b"), 201).get("id").asText();
        String picture = key("flashcards", "c.png");
        files.put(picture, FakeS3.PNG);
        call(put("/api/flashcards/" + card + "/image"), Map.of("key", picture), 200);

        call(delete("/api/decks/" + deck), null, 204);
        call(delete("/api/semesters/" + semester), null, 204);
        files.down(true);
        deletedFiles.run();
        assertThat(files.has(notes)).as("storage was down").isTrue();
        files.down(false);
        deletedFiles.run();
        assertThat(files.has(notes)).isFalse();
        assertThat(files.has(picture)).isFalse();
    }

    @Test
    void storageThatIsDownIsSaidPlainly() throws Exception {
        files.down(true);
        assertThat(material(key("materials", "a.pdf"), "application/pdf", 503).get("code").asText())
                .isEqualTo("STORAGE_UNAVAILABLE");
    }

    @Test
    void aRolledBackDeleteKeepsTheFile() throws Exception {
        String notes = key("materials", "a.png");
        files.put(notes, FakeS3.PNG);
        String id = material(notes, "image/png", 201).get("id").asText();
        new TransactionTemplate(tx).executeWithoutResult(t -> {
            jdbc.update("delete from lecture_materials where id = ?::uuid", id);
            t.setRollbackOnly();
        });
        deletedFiles.run();
        assertThat(files.has(notes)).isTrue();
    }
}
