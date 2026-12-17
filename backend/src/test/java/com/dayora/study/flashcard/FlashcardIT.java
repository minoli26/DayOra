package com.dayora.study.flashcard;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E13-01 and E13-03 end to end. */
class FlashcardIT extends AbstractIntegrationTest {

    private TestUser user;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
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
    void decksCardsAndSpacedRepetition() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));
        String deck = call(post("/api/decks"), Map.of("name", "Networking"), 201).get("id").asText();
        String a = call(post("/api/decks/" + deck + "/cards"), Map.of("front", "OSI layers?", "back", "7"), 201)
                .get("id").asText();
        String b = call(post("/api/decks/" + deck + "/cards"), Map.of("front", "TCP port of HTTPS?", "back", "443"),
                201).get("id").asText();
        call(post("/api/decks/" + deck + "/cards"), Map.of("front", " ", "back", "x"), 400);

        JsonNode d = call(get("/api/decks/" + deck), null, 200);
        assertThat(d.get("totalCards").asInt()).isEqualTo(2);
        assertThat(d.get("dueCards").asInt()).isEqualTo(2);
        assertThat(d.get("newCards").asInt()).isEqualTo(2);
        assertThat(call(get("/api/decks/" + deck + "/review"), null, 200)).hasSize(2);

        JsonNode good = call(post("/api/flashcards/" + a + "/review"), Map.of("rating", "GOOD"), 200);
        assertThat(good.get("intervalDays").asInt()).isEqualTo(1);
        assertThat(good.get("dueDate").asText()).isEqualTo(today.plusDays(1).toString());
        JsonNode again = call(post("/api/flashcards/" + b + "/review"), Map.of("rating", "AGAIN"), 200);
        assertThat(again.get("easeFactor").decimalValue()).isEqualByComparingTo("1.70");

        assertThat(call(get("/api/decks/" + deck + "/review"), null, 200)).isEmpty();
        assertThat(call(get("/api/flashcards/due-count"), null, 200).get("due").asLong()).isZero();

        call(put("/api/flashcards/" + a), Map.of("front", "How many OSI layers?", "back", "Seven"), 200);
        call(delete("/api/flashcards/" + b), null, 204);
        assertThat(call(get("/api/decks/" + deck + "/cards"), null, 200)).hasSize(1);
        call(post("/api/flashcards/" + a + "/review"), Map.of("rating", "MAYBE"), 400);
    }

    @Test
    void deckCanBelongToAModule() throws Exception {
        LocalDate today = LocalDate.now();
        String sem = call(post("/api/semesters"), Map.of("name", "S1", "startDate", today.minusWeeks(1).toString(),
                "endDate", today.plusWeeks(10).toString()), 201).get("id").asText();
        String mod = call(post("/api/modules"), Map.of("semesterId", sem, "code", "IT2010", "name", "Networks",
                "credits", 3), 201).get("id").asText();
        call(post("/api/decks"), Map.of("name", "Layers", "moduleId", mod), 201);
        call(post("/api/decks"), Map.of("name", "Free topic"), 201);
        JsonNode forModule = call(get("/api/decks?moduleId=" + mod), null, 200);
        assertThat(forModule).hasSize(1);
        assertThat(forModule.at("/0/module/code").asText()).isEqualTo("IT2010");
        user = TestUsers.register(mvc);
        call(post("/api/decks"), Map.of("name", "Hack", "moduleId", mod), 404);
    }
}
