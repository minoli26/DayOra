package com.dayora.demo;

import com.dayora.auth.repository.UserRepository;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.repository.TransactionRepository;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E00-11: the demo account is generated with months of history and can be reset with one call. */
class DemoSeedIT extends AbstractIntegrationTest {

    @Autowired
    DemoSeeder seeder;
    @Autowired
    UserRepository users;
    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired
    TransactionRepository transactions;

    @Test
    void seedsRealisticHistoryAndResetsCleanly() throws Exception {
        DemoSeeder.SeedResult first = seeder.reset();
        assertThat(first.contributors()).contains("finance");

        List<Transaction> rows = transactions.findAll().stream()
                .filter(t -> t.getUserId().equals(first.userId())).toList();
        assertThat(rows.size()).isGreaterThan(300);
        ZoneId zone = ZoneId.of("Asia/Colombo");
        LocalDate oldest = rows.stream().map(t -> t.getOccurredAt().atZone(zone).toLocalDate())
                .min(LocalDate::compareTo).orElseThrow();
        assertThat(oldest).isBefore(LocalDate.now(zone).minusMonths(3));
        assertThat(rows).anyMatch(t -> t.getType() == Transaction.Type.INCOME);

        // Reset: the old user and its data are gone, a fresh demo account exists.
        DemoSeeder.SeedResult second = seeder.reset();
        assertThat(second.userId()).isNotEqualTo(first.userId());
        assertThat(users.findById(first.userId())).isEmpty();
        assertThat(transactions.findAll()).noneMatch(t -> t.getUserId().equals(first.userId()));

        // The demo login works and the account is already onboarded with budgets, a bill and a goal.
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(TestUsers.json(Map.of("email", DemoSeeder.EMAIL, "password", DemoSeeder.PASSWORD))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode login = TestUsers.read(body);
        assertThat(login.at("/user/profile/onboardingCompleted").asBoolean()).isTrue();
        String token = "Bearer " + login.get("accessToken").asText();
        assertThat(read(get("/api/budgets"), token)).hasSizeGreaterThanOrEqualTo(3);
        assertThat(read(get("/api/goals"), token)).hasSize(1);
        assertThat(UUID.fromString(login.at("/user/id").asText())).isEqualTo(second.userId());
    }

    /** Someone who tried shared bills in the demo must not block the next reset. */
    @Test
    void resetsAfterSharedBillsWereUsed() {
        UUID demo = seeder.reset().userId();
        UUID group = jdbc.queryForObject("insert into expense_groups (name, created_by) values ('Annex', ?) returning id", UUID.class, demo);
        jdbc.update("""
                insert into group_members (group_id, user_id, invited_email, status, joined_at)
                values (?, ?, ?, 'ACTIVE', now())""", group, demo, DemoSeeder.EMAIL);
        jdbc.update("""
                insert into shared_expenses (group_id, paid_by, description, amount, expense_date, split_type, created_by)
                values (?, ?, 'Gas', 3000, current_date, 'EQUAL', ?)""", group, demo, demo);

        assertThat(seeder.reset().userId()).isNotEqualTo(demo);
        assertThat(jdbc.queryForObject("select count(*) from expense_groups where id = ?", Integer.class, group)).isZero();
    }

    private JsonNode read(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, String token)
            throws Exception {
        return TestUsers.read(mvc.perform(req.header("Authorization", token)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }
}
