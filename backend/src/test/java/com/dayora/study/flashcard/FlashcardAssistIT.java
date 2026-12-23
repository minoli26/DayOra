package com.dayora.study.flashcard;

import com.dayora.common.storage.StorageService;
import com.dayora.study.rag.RagFixtures;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E13-02 cards from lecture notes (review, edit, save) and E13-04 due reviews on Today and in a free slot. */
class FlashcardAssistIT extends AbstractIntegrationTest {

    @MockitoBean
    StorageService storage;

    private TestUser user;
    private String moduleId;
    private String deckId;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        String sem = call(post("/api/semesters"), Map.of("name", "S1", "startDate",
                LocalDate.now().minusWeeks(2).toString(), "endDate", LocalDate.now().plusWeeks(10).toString()), 201)
                .get("id").asText();
        moduleId = call(post("/api/modules"), Map.of("semesterId", sem, "code", "IT2040", "name", "Databases",
                "credits", 3), 201).get("id").asText();
        deckId = call(post("/api/decks"), Map.of("name", "Databases", "moduleId", moduleId), 201).get("id").asText();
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
    void suggestEditSaveAndPlanAReview() throws Exception {
        // nothing indexed yet
        assertThat(call(post("/api/decks/" + deckId + "/suggestions"), Map.of(), 400).get("code").asText())
                .isEqualTo("NO_INDEXED_MATERIALS");

        String key = "users/" + user.id() + "/materials/n.pdf";
        byte[] pdf = RagFixtures.pdf(RagFixtures.NORMALISATION);
        when(storage.read(eq(user.id()), anyString(), anyLong())).thenReturn(pdf);
        String material = call(post("/api/modules/" + moduleId + "/materials"), Map.of("key", key, "fileName",
                "Lecture 05.pdf", "contentType", "application/pdf", "size", pdf.length), 201).get("id").asText();
        call(post("/api/materials/" + material + "/index"), null, 200);

        JsonNode s = call(post("/api/decks/" + deckId + "/suggestions"), Map.of("count", 5), 200);
        assertThat(s.get("ai").asBoolean()).isFalse();
        JsonNode cards = s.get("cards");
        assertThat(cards.size()).isBetween(3, 5);
        assertThat(cards.get(0).get("source").get("title").asText()).isEqualTo("Lecture 05");
        assertThat(call(get("/api/decks/" + deckId + "/cards"), null, 200)).isEmpty(); // not saved yet

        // the student edits one card and keeps two
        JsonNode saved = call(post("/api/decks/" + deckId + "/cards/batch"), Map.of("cards", List.of(
                Map.of("front", cards.get(0).get("front").asText(), "back", "My own words"),
                Map.of("front", cards.get(1).get("front").asText(), "back", cards.get(1).get("back").asText()),
                Map.of("front", cards.get(0).get("front").asText(), "back", "twice"))), 201);
        assertThat(saved.get("created").asInt()).isEqualTo(2);
        assertThat(saved.get("skipped").asInt()).isEqualTo(1);
        assertThat(call(get("/api/decks/" + deckId + "/cards"), null, 200)).extracting(c -> c.get("back").asText())
                .contains("My own words");
        JsonNode again = call(post("/api/decks/" + deckId + "/suggestions"), Map.of("count", 5), 200);
        assertThat(again.get("cards").get(again.get("cards").size() - 1).get("duplicate").asBoolean()).isTrue();

        // E13-04 new cards are due today: Today shows the badge, and a review is planned in a free slot
        JsonNode overview = call(get("/api/flashcards/reviews"), null, 200);
        assertThat(overview.get("due").asInt()).isEqualTo(2);
        assertThat(overview.get("nextDays")).hasSize(7);
        assertThat(overview.get("planned").isNull()).isTrue();
        JsonNode today = call(get("/api/today"), null, 200);
        assertThat(today.get("smart").findValues("id").stream().map(JsonNode::asText)).contains("flashcards-due");

        JsonNode planned = call(post("/api/flashcards/review-session"), null, 200);
        assertThat(planned.get("created").asBoolean()).isTrue();
        assertThat(planned.get("minutes").asInt()).isEqualTo(10);
        JsonNode session = planned.get("session");
        assertThat(session.get("title").asText()).isEqualTo("Flashcard review \u00B7 2 cards");
        assertThat(Instant.parse(session.get("plannedStart").asText())).isAfter(Instant.now().minusSeconds(120));
        assertThat(call(post("/api/flashcards/review-session"), null, 200).get("created").asBoolean()).isFalse();
        assertThat(call(get("/api/flashcards/reviews"), null, 200).get("planned").get("id").asText())
                .isEqualTo(session.get("id").asText());
        String from = LocalDate.now().toString();
        String to = LocalDate.now().plusDays(3).toString();
        assertThat(call(get("/api/calendar/events?from=" + from + "&to=" + to), null, 200).findValues("title").stream()
                .map(JsonNode::asText)).anyMatch(t -> t.startsWith("Flashcard review"));
    }

    @Test
    void nothingDueNothingPlanned() throws Exception {
        assertThat(call(post("/api/flashcards/review-session"), null, 400).get("code").asText()).isEqualTo("NOTHING_DUE");
    }
}
