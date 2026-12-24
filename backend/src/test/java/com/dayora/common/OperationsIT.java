package com.dayora.common;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dayora.common.time.AppClock;
import com.dayora.personal.service.PersonalTaskService;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.Parallel;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.dayora.work.time.service.ScheduleService;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/** What operators rely on: request ids, metrics for administrators only, jobs that run on two servers at once. */
class OperationsIT extends AbstractIntegrationTest {

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    AppClock clock;
    @Autowired
    ScheduleService schedule;
    @Autowired
    PersonalTaskService tasks;

    @Test
    void everyAnswerHasARequestId() throws Exception {
        String own = mvc.perform(get("/api/health")).andReturn().getResponse().getHeader("X-Request-Id");
        assertThat(own).hasSize(36);
        assertThat(mvc.perform(get("/api/health").header("X-Request-Id", "trace-12345")).andReturn().getResponse()
                .getHeader("X-Request-Id")).isEqualTo("trace-12345");
        assertThat(mvc.perform(get("/api/me").header("X-Request-Id", "bad id\nINFO forged")).andReturn().getResponse()
                .getHeader("X-Request-Id")).as("nothing strange gets into the log").hasSize(36);
    }

    @Test
    void metricsAreForAdministrators() throws Exception {
        TestUser user = TestUsers.register(mvc);
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mvc.perform(user.auth(get("/actuator/metrics"))).andExpect(status().isForbidden());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        jdbc.update("update users set role = 'ADMIN' where id = ?", user.id());
        String token = TestUsers.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", user.email(), "password", user.password())))).andReturn().getResponse()
                .getContentAsString()).get("accessToken").asText();
        mvc.perform(get("/actuator/metrics").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
    }

    @Test
    void twoServersSendAReminderOnce() throws Exception {
        TestUser user = TestUsers.register(mvc);
        Instant soon = clock.now().plus(Duration.ofMinutes(20));
        for (int i = 0; i < 10; i++) {
            mvc.perform(user.auth(post("/api/meetings")).contentType(MediaType.APPLICATION_JSON).content(json(Map.of(
                    "title", "Meeting " + i, "startsAt", soon.toString(), "endsAt", soon.plusSeconds(1800).toString(),
                    "reminderMinutes", 30)))).andExpect(status().isCreated());
            mvc.perform(user.auth(post("/api/personal-tasks")).contentType(MediaType.APPLICATION_JSON).content(json(Map.of(
                    "title", "To-do " + i, "category", "OTHER", "dueDate", clock.today().toString(), "dueTime", "00:01",
                    "reminderMinutes", 30)))).andExpect(status().isCreated());
        }
        Parallel.run(4, () -> schedule.sendDueReminders() + tasks.sendDueReminders());
        assertThat(jdbc.queryForObject("""
                select count(*) from notifications where user_id = ? and type in ('MEETING_REMINDER', 'PERSONAL_TASK_REMINDER')""",
                Integer.class, user.id())).isEqualTo(20);
    }

    /** Deleting a row checks every table that points to it, so those columns need an index on the big tables. */
    @Test
    void referencesToTransactionsAndWalletsAreIndexed() {
        assertThat(jdbc.queryForList("""
                select c.conrelid::regclass || '.' || a.attname
                from pg_constraint c join pg_attribute a on a.attrelid = c.conrelid and a.attnum = c.conkey[1]
                where c.contype = 'f' and (c.confrelid = 'transactions'::regclass
                    or (c.confrelid = 'wallets'::regclass and c.conrelid = 'transactions'::regclass))
                  and not exists (select 1 from pg_index i where i.indrelid = c.conrelid and i.indkey[0] = c.conkey[1])""",
                String.class)).isEmpty();
    }
}
