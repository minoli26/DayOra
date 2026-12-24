package com.dayora.finance.transaction;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.FakeS3;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E02-01 .. E02-09 and data isolation (E01-08) against a real PostgreSQL. */
class TransactionIT extends AbstractIntegrationTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    software.amazon.awssdk.services.s3.S3Client s3;

    private TestUser user;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expectedStatus) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private String categoryId(String parent, String child) throws Exception {
        for (JsonNode p : call(get("/api/categories"), null, 200)) {
            if (p.get("name").asText().equals(parent)) {
                if (child == null) {
                    return p.get("id").asText();
                }
                for (JsonNode c : p.get("children")) {
                    if (c.get("name").asText().equals(child)) {
                        return c.get("id").asText();
                    }
                }
            }
        }
        throw new AssertionError("category not found " + parent + "/" + child);
    }

    private Map<String, Object> expense(double amount, String categoryId, String note) {
        Map<String, Object> m = new HashMap<>();
        m.put("type", "EXPENSE");
        m.put("amount", amount);
        m.put("categoryId", categoryId);
        m.put("note", note);
        return m;
    }

    @Test
    void newUserGetsDefaultCategoryTreeAndCashWallet() throws Exception {
        JsonNode tree = call(get("/api/categories"), null, 200);
        assertThat(tree).hasSize(12);
        assertThat(tree.get(0).get("name").asText()).isEqualTo("Boarding / Rent");
        assertThat(categoryId("Food", "Tea time & snacks")).isNotBlank();
        assertThat(categoryId("Transport", "Ride-hailing (PickMe / Uber)")).isNotBlank();
        assertThat(tree.get(1).get("icon").asText()).isEqualTo("utensils");

        JsonNode wallets = call(get("/api/wallets"), null, 200);
        assertThat(wallets.get("wallets").get(0).get("name").asText()).isEqualTo("Cash");
        assertThat(wallets.get("totalBalance").decimalValue()).isZero();
    }

    @Test
    void recordingExpenseAndIncomeUpdatesBalanceImmediately() throws Exception {
        call(post("/api/transactions"), Map.of("type", "INCOME", "amount", 20000, "incomeType", "ALLOWANCE"), 201);
        JsonNode tea = call(post("/api/transactions"), expense(80, categoryId("Food", "Tea time & snacks"), "tea"),
                201);
        assertThat(tea.get("categoryName").asText()).isEqualTo("Tea time & snacks");
        assertThat(tea.get("parentCategoryName").asText()).isEqualTo("Food");
        assertThat(tea.get("occurredAt").asText()).isNotBlank();

        assertThat(call(get("/api/wallets"), null, 200).get("totalBalance").decimalValue())
                .isEqualByComparingTo("19920");

        String today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Colombo")).toString();
        JsonNode summary = call(get("/api/transactions/summary").param("from", today).param("to", today), null, 200);
        assertThat(summary.get("expense").decimalValue()).isEqualByComparingTo("80");
        assertThat(summary.get("income").decimalValue()).isEqualByComparingTo("20000");
    }

    @Test
    void validationRules() throws Exception {
        // amount must be > 0
        call(post("/api/transactions"), expense(0, categoryId("Food", "Lunch"), null), 400);
        // a category with sub-categories needs a sub-category
        JsonNode err = call(post("/api/transactions"), expense(100, categoryId("Food", null), null), 400);
        assertThat(err.get("code").asText()).isEqualTo("SUBCATEGORY_REQUIRED");
        // leaf top-level category is fine
        call(post("/api/transactions"), expense(120, categoryId("Stationery & Printing", null), "printing"), 201);
        // income needs an income type
        call(post("/api/transactions"), Map.of("type", "INCOME", "amount", 100), 400);
    }

    @Test
    void transfersMoveMoneyButAreNotIncomeOrExpense() throws Exception {
        String cash = call(get("/api/wallets"), null, 200).get("wallets").get(0).get("id").asText();
        String bank = call(post("/api/wallets"), Map.of("name", "BOC", "type", "BANK", "openingBalance", 50000), 201)
                .get("id").asText();
        call(post("/api/wallets/transfer"), Map.of("fromWalletId", bank, "toWalletId", cash, "amount", 5000), 201);

        JsonNode wallets = call(get("/api/wallets"), null, 200);
        assertThat(wallets.get("totalBalance").decimalValue()).isEqualByComparingTo("50000");
        assertThat(wallets.get("wallets").get(0).get("balance").decimalValue()).isEqualByComparingTo("5000");
        assertThat(wallets.get("wallets").get(1).get("balance").decimalValue()).isEqualByComparingTo("45000");

        call(post("/api/wallets/transfer"), Map.of("fromWalletId", cash, "toWalletId", cash, "amount", 1), 400);
    }

    @Test
    void editAndDeleteRecalculateBalance() throws Exception {
        String lunch = categoryId("Food", "Lunch-out");
        String id = call(post("/api/transactions"), expense(650, lunch, "lunch out"), 201).get("id").asText();
        call(put("/api/transactions/" + id), expense(600, lunch, "lunch out"), 200);
        assertThat(call(get("/api/wallets"), null, 200).get("totalBalance").decimalValue())
                .isEqualByComparingTo("-600");
        call(delete("/api/transactions/" + id), null, 204);
        assertThat(call(get("/api/wallets"), null, 200).get("totalBalance").decimalValue()).isZero();
        call(get("/api/transactions/" + id), null, 404);
    }

    @Test
    void historyFiltersSearchAndDailyTotals() throws Exception {
        String bus = categoryId("Transport", "Bus");
        String tea = categoryId("Food", "Tea time & snacks");
        call(post("/api/transactions"), expense(60, bus, "bus to campus"), 201);
        call(post("/api/transactions"), expense(80, tea, "tea"), 201);
        Map<String, Object> pickme = expense(450, categoryId("Transport", "Ride-hailing (PickMe / Uber)"), null);
        pickme.put("merchant", "PickMe");
        call(post("/api/transactions"), pickme, 201);

        JsonNode transport = call(get("/api/transactions").param("categoryId", categoryId("Transport", null)),
                null, 200);
        assertThat(transport.get("totalItems").asInt()).isEqualTo(2);

        JsonNode search = call(get("/api/transactions").param("q", "pick"), null, 200);
        assertThat(search.get("totalItems").asInt()).isEqualTo(1);

        JsonNode amount = call(get("/api/transactions").param("minAmount", "70").param("maxAmount", "100"), null,
                200);
        assertThat(amount.get("items").get(0).get("amount").decimalValue()).isEqualByComparingTo("80");

        JsonNode all = call(get("/api/transactions").param("size", "2"), null, 200);
        assertThat(all.get("totalPages").asInt()).isEqualTo(2);
        assertThat(all.get("dailyTotals").get(0).get("expense").decimalValue()).isEqualByComparingTo("590");
    }

    @Test
    void customCategoriesCanBeAddedRenamedHiddenButNotDeletedWhenUsed() throws Exception {
        String food = categoryId("Food", null);
        String kottu = call(post("/api/categories"), Map.of("name", "Kottu nights", "parentId", food), 201)
                .get("id").asText();
        call(post("/api/categories"), Map.of("name", "kottu NIGHTS", "parentId", food), 409);
        call(patch("/api/categories/" + kottu), Map.of("name", "Kottu", "color", "#123456"), 200);
        call(post("/api/transactions"), expense(900, kottu, null), 201);

        JsonNode err = call(delete("/api/categories/" + kottu), null, 409);
        assertThat(err.get("code").asText()).isEqualTo("CATEGORY_IN_USE");
        call(patch("/api/categories/" + kottu), Map.of("hidden", true), 200);
        JsonNode visible = call(get("/api/categories"), null, 200);
        assertThat(visible.toString()).doesNotContain("Kottu");

        String unused = call(post("/api/categories"), Map.of("name", "Laundry"), 201).get("id").asText();
        call(delete("/api/categories/" + unused), null, 204);
    }

    @Test
    void favouritesRecordInOneTapAndFrequentExpensesAreSuggested() throws Exception {
        String tea = categoryId("Food", "Tea time & snacks");
        for (int i = 0; i < 3; i++) {
            call(post("/api/transactions"), expense(80, tea, "Tea"), 201);
        }
        JsonNode suggestions = call(get("/api/favourites/suggestions"), null, 200);
        assertThat(suggestions.get(0).get("label").asText()).isEqualTo("Tea");
        assertThat(suggestions.get(0).get("timesUsed").asInt()).isEqualTo(3);

        String fav = call(post("/api/favourites"), Map.of("label", "Tea", "amount", 80, "categoryId", tea), 201)
                .get("id").asText();
        JsonNode recorded = call(post("/api/favourites/" + fav + "/use"), null, 201);
        assertThat(recorded.get("amount").decimalValue()).isEqualByComparingTo("80");
        assertThat(call(get("/api/favourites"), null, 200).get(0).get("useCount").asInt()).isEqualTo(1);
        assertThat(call(get("/api/favourites/suggestions"), null, 200)).isEmpty();
    }

    @Test
    void receiptUploadUrlAndAttach() throws Exception {
        String id = call(post("/api/transactions"), expense(1200, categoryId("Shopping", null), "groceries"), 201)
                .get("id").asText();
        JsonNode upload = call(post("/api/transactions/" + id + "/receipt/upload-url"),
                Map.of("fileName", "bill.jpg", "contentType", "image/jpeg", "size", 1000), 200);
        String key = upload.get("key").asText();
        assertThat(key).startsWith("users/" + user.id() + "/receipts/");

        FakeS3 files = new FakeS3(s3);
        assertThat(call(put("/api/transactions/" + id + "/receipt"), Map.of("key", key), 400).get("code").asText())
                .isEqualTo("FILE_MISSING");
        files.put(key, "<html><script>alert(1)</script></html>".getBytes());
        assertThat(call(put("/api/transactions/" + id + "/receipt"), Map.of("key", key), 400).get("code").asText())
                .isEqualTo("FILE_TYPE_NOT_ALLOWED");
        files.put(key, FakeS3.PNG);
        JsonNode attached = call(put("/api/transactions/" + id + "/receipt"), Map.of("key", key), 200);
        assertThat(attached.get("hasReceipt").asBoolean()).isTrue();
        assertThat(attached.get("receiptUrl").asText()).contains("X-Amz-Signature");

        call(put("/api/transactions/" + id + "/receipt"),
                Map.of("key", "users/" + UUID.randomUUID() + "/receipts/x.jpg"), 404);
        call(post("/api/transactions/" + id + "/receipt/upload-url"),
                Map.of("fileName", "bill.pdf", "contentType", "application/pdf", "size", 1000), 400);
    }

    @Test
    void usersCannotSeeOrChangeEachOthersData() throws Exception {
        String id = call(post("/api/transactions"), expense(80, categoryId("Food", "Tea time & snacks"), "secret"),
                201).get("id").asText();
        TestUser other = TestUsers.register(mvc);

        mvc.perform(other.auth(get("/api/transactions/" + id))).andExpect(status().isNotFound());
        mvc.perform(other.auth(delete("/api/transactions/" + id))).andExpect(status().isNotFound());
        mvc.perform(other.auth(get("/api/transactions")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0));
        // using another user's category is rejected too
        mvc.perform(other.auth(post("/api/transactions")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(expense(10, categoryId("Food", "Lunch"), null))))
                .andExpect(status().isNotFound());
    }

    @Test
    void creditCardAndSavingsWallets() throws Exception {
        // credit cards can start below zero (money owed); savings accounts are their own type
        assertThat(call(post("/api/wallets"), Map.of("name", "HNB Visa", "type", "CREDIT_CARD", "openingBalance", -12000), 201)
                .get("balance").decimalValue()).isEqualByComparingTo("-12000");
        assertThat(call(post("/api/wallets"), Map.of("name", "Fixed deposit", "type", "SAVINGS", "openingBalance", 100000), 201)
                .get("type").asText()).isEqualTo("SAVINGS");
    }

    @Test
    void onlyUnusedWalletsCanBeDeleted() throws Exception {
        String unused = call(post("/api/wallets"), Map.of("name", "Added by mistake", "type", "BANK", "openingBalance", 0), 201)
                .get("id").asText();
        call(delete("/api/wallets/" + unused), null, 204);

        String cash = call(get("/api/wallets"), null, 200).get("wallets").get(0).get("id").asText();
        String bank = call(post("/api/wallets"), Map.of("name", "BOC", "type", "BANK", "openingBalance", 1000), 201).get("id").asText();
        call(post("/api/wallets/transfer"), Map.of("fromWalletId", cash, "toWalletId", bank, "amount", 100), 201);
        call(delete("/api/wallets/" + bank), null, 400); // used by a transfer: archive instead
        assertThat(call(get("/api/wallets"), null, 200).get("wallets").size()).isEqualTo(2);
    }
}
