package com.dayora.finance.shared;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E06-01 .. E06-03 with three real accounts. */
class SharedExpenseIT extends AbstractIntegrationTest {

    private JsonNode call(TestUser u, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(u.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private String leafCategory(TestUser u) throws Exception {
        return call(u, get("/api/categories"), null, 200).get(0).get("children").get(1).get("id").asText();
    }

    @Test
    void roommatesShareABillAndSettleUp() throws Exception {
        TestUser nimal = TestUsers.register(mvc);
        TestUser kasun = TestUsers.register(mvc);
        TestUser sachini = TestUsers.register(mvc);

        // E06-01: invite by email, invitee must accept
        JsonNode group = call(nimal, post("/api/groups"), Map.of("name", "Boarding room 4",
                "inviteEmails", List.of(kasun.email(), sachini.email())), 201);
        String groupId = group.get("id").asText();
        call(kasun, get("/api/groups/" + groupId), null, 404);

        JsonNode invites = call(kasun, get("/api/groups/invites"), null, 200);
        assertThat(invites.get(0).get("groupName").asText()).isEqualTo("Boarding room 4");
        call(kasun, post("/api/groups/invites/" + invites.get(0).get("memberId").asText() + "/accept"), null, 200);
        String sachiniInvite = call(sachini, get("/api/groups/invites"), null, 200).get(0).get("memberId").asText();
        call(sachini, post("/api/groups/invites/" + sachiniInvite + "/accept"), null, 200);
        call(nimal, post("/api/groups/" + groupId + "/invites"), Map.of("email", kasun.email()), 409);

        // E06-02: Nimal pays electricity 3000 split equally; his share becomes his own expense
        JsonNode afterBill = call(nimal, post("/api/groups/" + groupId + "/expenses"), Map.of(
                "description", "Electricity bill", "amount", 3000, "splitType", "EQUAL",
                "categoryId", leafCategory(nimal)), 201);
        assertThat(afterBill.get("myBalance").decimalValue()).isEqualByComparingTo("2000");
        assertThat(call(nimal, get("/api/wallets"), null, 200).get("totalBalance").decimalValue())
                .isEqualByComparingTo("-1000");

        // amount split that does not add up is rejected
        call(kasun, post("/api/groups/" + groupId + "/expenses"), Map.of("description", "Dinner", "amount", 1800,
                "splitType", "AMOUNT", "shares", List.of(Map.of("userId", kasun.id(), "amount", 1000),
                        Map.of("userId", nimal.id(), "amount", 500))), 400);
        // Kasun pays dinner 1800 split by amount
        call(kasun, post("/api/groups/" + groupId + "/expenses"), Map.of("description", "Dinner", "amount", 1800,
                "splitType", "AMOUNT", "shares", List.of(Map.of("userId", kasun.id(), "amount", 600),
                        Map.of("userId", nimal.id(), "amount", 600), Map.of("userId", sachini.id(), "amount", 600))),
                201);

        // E06-03: balances and simplified debts. Nimal +2000-600 = 1400, Kasun -1000+1200 = 200, Sachini -1600
        JsonNode detail = call(sachini, get("/api/groups/" + groupId), null, 200);
        assertThat(detail.get("myBalance").decimalValue()).isEqualByComparingTo("-1600");
        assertThat(detail.get("simplifiedDebts")).hasSize(2);
        assertThat(detail.get("expenses")).hasSize(2);

        call(sachini, post("/api/groups/" + groupId + "/leave"), null, 409);
        JsonNode settled = call(sachini, post("/api/groups/" + groupId + "/settlements"),
                Map.of("toUserId", nimal.id(), "amount", 1400), 201);
        settled = call(sachini, post("/api/groups/" + groupId + "/settlements"),
                Map.of("toUserId", kasun.id(), "amount", 200), 201);
        assertThat(settled.get("myBalance").decimalValue()).isEqualByComparingTo("0");
        assertThat(settled.get("simplifiedDebts")).isEmpty();
        call(sachini, post("/api/groups/" + groupId + "/leave"), null, 204);
        call(sachini, get("/api/groups/" + groupId), null, 404);

        // record own share later
        String dinner = call(kasun, get("/api/groups/" + groupId), null, 200).get("expenses").get(0).get("id")
                .asText();
        call(nimal, post("/api/groups/" + groupId + "/expenses/" + dinner + "/record-my-share"),
                Map.of("categoryId", leafCategory(nimal)), 200);
        call(nimal, post("/api/groups/" + groupId + "/expenses/" + dinner + "/record-my-share"),
                Map.of("categoryId", leafCategory(nimal)), 409);
    }

    @Test
    void outsidersCannotSeeAGroup() throws Exception {
        TestUser owner = TestUsers.register(mvc);
        TestUser stranger = TestUsers.register(mvc);
        String id = call(owner, post("/api/groups"), Map.of("name", "Room"), 201).get("id").asText();
        call(stranger, get("/api/groups/" + id), null, 404);
        call(stranger, post("/api/groups/" + id + "/expenses"),
                Map.of("description", "x", "amount", 10, "splitType", "EQUAL"), 404);
    }
}
