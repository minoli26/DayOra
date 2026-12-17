package com.dayora.study.progress;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E14-01 .. E14-03 end to end. */
class ProgressIT extends AbstractIntegrationTest {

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

    private String module(String sem, String code, int credits) throws Exception {
        return call(post("/api/modules"), Map.of("semesterId", sem, "code", code, "name", code, "credits", credits),
                201).get("id").asText();
    }

    @Test
    void progressGpaAndPrediction() throws Exception {
        LocalDate today = LocalDate.now();
        String past = call(post("/api/semesters"), Map.of("name", "Y1S2", "startDate", today.minusWeeks(40).toString(),
                "endDate", today.minusWeeks(22).toString()), 201).get("id").asText();
        String oop = module(past, "SE1020", 4);
        String db = module(past, "IT1040", 3);
        String now = call(post("/api/semesters"), Map.of("name", "Y2S1", "startDate", today.minusWeeks(8).toString(),
                "endDate", today.plusWeeks(8).toString(), "active", true), 201).get("id").asText();
        String se = module(now, "SE2020", 3);
        String ds = module(now, "IT2030", 3);

        // Graded work in SE2020: 70% (weight 20) then 85% (weight 30) -> 79.0 weighted, trending up.
        String a = call(post("/api/assignments"), Map.of("moduleId", se, "title", "CW1", "weight", 20,
                "dueAt", Instant.now().minus(Duration.ofDays(20)).toString()), 201).get("id").asText();
        call(post("/api/assignments/" + a + "/grade"), Map.of("marks", 70), 200);
        String e = call(post("/api/exams"), Map.of("moduleId", se, "title", "Mid", "weight", 30,
                "startsAt", Instant.now().minus(Duration.ofDays(5)).toString()), 201).get("id").asText();
        call(post("/api/exams/" + e + "/result"), Map.of("marks", 85), 200);

        JsonNode progress = call(get("/api/progress/modules"), null, 200);
        assertThat(progress).hasSize(2);
        JsonNode p = progress.get(1).at("/module/code").asText().equals("SE2020") ? progress.get(1) : progress.get(0);
        assertThat(p.get("currentAverage").decimalValue()).isEqualByComparingTo("79.0");
        assertThat(p.get("gradedWeight").decimalValue()).isEqualByComparingTo("50");
        assertThat(p.get("currentLetter").asText()).isEqualTo("A");
        assertThat(p.get("trend").asText()).isEqualTo("UP");
        assertThat(p.get("scores")).hasSize(2);

        // Past results: A (4.0 x 4) and B (3.0 x 3) -> 3.57
        call(put("/api/modules/" + oop + "/result"), Map.of("letter", "A"), 200);
        call(put("/api/modules/" + db + "/result"), Map.of("mark", 62), 200);
        call(put("/api/modules/" + db + "/result"), Map.of("letter", "Z"), 400);
        JsonNode gpa = call(get("/api/gpa"), null, 200);
        assertThat(gpa.get("cumulativeGpa").decimalValue()).isEqualByComparingTo("3.57");
        assertThat(gpa.get("totalCredits").decimalValue()).isEqualByComparingTo("7");

        // What if: A in SE2020 and C in IT2030 -> semester 3.00; target 3.6 needs 3.63 avg over 6 credits (A-).
        JsonNode pred = call(post("/api/gpa/predict"), Map.of("expected", List.of(Map.of("moduleId", se, "letter", "A"),
                Map.of("moduleId", ds, "letter", "C")), "targetGpa", 3.6), 200);
        assertThat(pred.get("semesterGpa").decimalValue()).isEqualByComparingTo("3.00");
        assertThat(pred.get("cumulativeGpa").decimalValue()).isEqualByComparingTo("3.31");
        assertThat(pred.get("requiredPoints").decimalValue()).isEqualByComparingTo("3.63");
        assertThat(pred.get("requiredLetter").asText()).isEqualTo("A-");
        assertThat(pred.get("achievable").asBoolean()).isTrue();
        JsonNode impossible = call(post("/api/gpa/predict"), Map.of("expected", List.of(), "targetGpa", 4.4), 200);
        assertThat(impossible.get("achievable").asBoolean()).isFalse();

        // Module page shows the current average.
        assertThat(call(get("/api/modules/" + se), null, 200).get("summary").findValuesAsText("value"))
                .contains("79% (A)");
        call(delete("/api/modules/" + db + "/result"), null, 204);
        assertThat(call(get("/api/gpa"), null, 200).get("cumulativeGpa").decimalValue()).isEqualByComparingTo("4.00");
    }

    @Test
    void customGradeScale() throws Exception {
        assertThat(call(get("/api/grade-scale"), null, 200)).hasSize(12);
        JsonNode saved = call(put("/api/grade-scale"), List.of(Map.of("letter", "P", "minMark", 50, "points", 4),
                Map.of("letter", "F", "minMark", 0, "points", 0)), 200);
        assertThat(saved).hasSize(2);
        call(put("/api/grade-scale"), List.of(Map.of("letter", "P", "minMark", 50, "points", 4)), 400);
        call(put("/api/grade-scale"), List.of(Map.of("letter", "P", "minMark", 0, "points", 9)), 400);
        assertThat(call(post("/api/grade-scale/reset"), null, 200)).hasSize(12);
    }
}
