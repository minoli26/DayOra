package com.dayora.finance.smartentry;

import com.dayora.finance.smartentry.ocr.OcrEngine;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.FakeS3;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashMap;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E08-01, 03, 04, 05 end to end. The AI fallback is off (no API key) and OCR is mocked. */
class SmartEntryIT extends AbstractIntegrationTest {

    @MockitoBean
    OcrEngine ocr;

    private TestUser user;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        when(ocr.available()).thenReturn(true);
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private String categoryId(String parent, String child) throws Exception {
        for (JsonNode c : call(get("/api/categories"), null, 200)) {
            if (c.get("name").asText().equals(parent)) {
                if (child == null) {
                    return c.get("id").asText();
                }
                for (JsonNode k : c.get("children")) {
                    if (k.get("name").asText().equals(child)) {
                        return k.get("id").asText();
                    }
                }
            }
        }
        throw new AssertionError("No category " + parent + "/" + child);
    }

    @Test
    void parsesSuggestsAndLearnsFromCorrections() throws Exception {
        JsonNode st = call(get("/api/smart-entry/status"), null, 200);
        assertThat(st.get("aiEnabled").asBoolean()).isFalse();
        assertThat(st.get("ocrEnabled").asBoolean()).isTrue();
        // A fresh account has no history, so this is exactly the built-in corpus: every row must match a default category.
        assertThat(st.get("trainingSamples").asInt()).isEqualTo(150);

        JsonNode s = call(post("/api/smart-entry/parse"), Map.of("text", "pickme 650 yesterday ezcash"), 200);
        assertThat(s.get("parser").asText()).isEqualTo("RULES");
        assertThat(s.get("type").asText()).isEqualTo("EXPENSE");
        assertThat(s.get("amount").decimalValue()).isEqualByComparingTo("650");
        assertThat(s.get("paymentMethod").asText()).isEqualTo("EWALLET");
        assertThat(s.get("category").get("name").asText()).isEqualTo("Ride-hailing (PickMe / Uber)");
        assertThat(s.get("category").get("parentName").asText()).isEqualTo("Transport");
        String predicted = s.get("category").get("categoryId").asText();

        // The user says it was really the bus: the transaction is saved and the correction remembered.
        String bus = categoryId("Transport", "Bus");
        Map<String, Object> tx = new HashMap<>();
        tx.put("type", "EXPENSE");
        tx.put("amount", 650);
        tx.put("categoryId", bus);
        tx.put("paymentMethod", "EWALLET");
        tx.put("occurredAt", s.get("occurredAt").asText());
        tx.put("note", "Pickme");
        JsonNode saved = call(post("/api/smart-entry/confirm"),
                Map.of("text", "pickme 650 yesterday ezcash", "source", "VOICE", "predictedCategoryId", predicted,
                        "transaction", tx), 201);
        assertThat(saved.get("categoryName").asText()).isEqualTo("Bus");
        assertThat(call(get("/api/smart-entry/status"), null, 200).get("corrections").asLong()).isEqualTo(1);

        JsonNode again = call(post("/api/smart-entry/parse"), Map.of("text", "pickme 300"), 200);
        assertThat(again.get("category").get("name").asText()).isEqualTo("Bus");

        // Accepting the suggestion as-is is not a correction.
        tx.put("categoryId", again.get("category").get("categoryId").asText());
        call(post("/api/smart-entry/confirm"), Map.of("text", "pickme 300", "source", "TEXT",
                "predictedCategoryId", again.get("category").get("categoryId").asText(), "transaction", tx), 201);
        assertThat(call(get("/api/smart-entry/status"), null, 200).get("corrections").asLong()).isEqualTo(1);
    }

    @Test
    void handlesIncomeMissingAmountsAndBadInput() throws Exception {
        JsonNode inc = call(post("/api/smart-entry/parse"), Map.of("text", "got 25k allowance from home"), 200);
        assertThat(inc.get("type").asText()).isEqualTo("INCOME");
        assertThat(inc.get("incomeType").asText()).isEqualTo("ALLOWANCE");
        assertThat(inc.get("amount").decimalValue()).isEqualByComparingTo("25000");
        assertThat(inc.get("category").isNull()).isTrue();

        JsonNode none = call(post("/api/smart-entry/parse"), Map.of("text", "coffee with friends"), 200);
        assertThat(none.get("amount").isNull()).isTrue();
        assertThat(none.get("warnings").toString()).contains("No amount found.");

        call(post("/api/smart-entry/parse"), Map.of("text", " "), 400);
        Map<String, Object> transfer = Map.of("type", "TRANSFER", "amount", 10);
        assertThat(call(post("/api/smart-entry/confirm"), Map.of("source", "TEXT", "transaction", transfer), 400)
                .get("code").asText()).isEqualTo("TRANSFER_NOT_SUPPORTED");
    }

    @Test
    void readsReceiptPhotos() throws Exception {
        when(ocr.read(any())).thenReturn("""
                KEELLS SUPER
                Date: 12/12/2026
                Milk 1L      450.00
                Bread        180.00
                TOTAL        630.00
                """);
        MockMultipartFile photo = new MockMultipartFile("file", "r.png", "image/png", FakeS3.PNG);
        JsonNode s = call(multipart("/api/smart-entry/receipt").file(photo), null, 200);
        assertThat(s.get("parser").asText()).isEqualTo("RECEIPT");
        assertThat(s.get("source").asText()).isEqualTo("RECEIPT");
        assertThat(s.get("amount").decimalValue()).isEqualByComparingTo("630.00");
        assertThat(s.get("merchant").asText()).isEqualTo("KEELLS SUPER");
        assertThat(s.get("category").get("name").asText()).isEqualTo("Shopping");
        assertThat(s.get("ocrText").asText()).contains("TOTAL");

        MockMultipartFile pdf = new MockMultipartFile("file", "r.pdf", "application/pdf", new byte[] {1});
        assertThat(call(multipart("/api/smart-entry/receipt").file(pdf), null, 400).get("code").asText())
                .isEqualTo("UNSUPPORTED_FILE");

        MockMultipartFile page = new MockMultipartFile("file", "r.png", "image/png", "<html><script>".getBytes());
        assertThat(call(multipart("/api/smart-entry/receipt").file(page), null, 400).get("code").asText())
                .as("not a photo, whatever the browser says").isEqualTo("UNSUPPORTED_FILE");

        when(ocr.available()).thenReturn(false);
        assertThat(call(multipart("/api/smart-entry/receipt").file(photo), null, 503).get("code").asText())
                .isEqualTo("OCR_UNAVAILABLE");
    }
}
