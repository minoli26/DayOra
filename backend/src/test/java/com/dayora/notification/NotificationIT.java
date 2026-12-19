package com.dayora.notification;

import com.dayora.common.time.AppClock;
import com.dayora.notification.alarm.AlarmService;
import com.dayora.notification.reminder.ReminderService;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E19-01 .. E19-06 end to end. The scheduled jobs also run here, so checks look at the result, not at counts. */
class NotificationIT extends AbstractIntegrationTest {

    private static final String P256DH =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";

    @Autowired
    private AppClock clock;
    @Autowired
    private ReminderService reminderService;
    @Autowired
    private AlarmService alarmService;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private JdbcTemplate jdbc;

    private TestUser user;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
    }

    private JsonNode call(TestUser who, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(who.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        return call(user, req, body, expected);
    }

    private long count(String type) throws Exception {
        long n = 0;
        for (JsonNode x : call(get("/api/notifications"), null, 200)) {
            n += type.equals(x.get("type").asText()) ? 1 : 0;
        }
        return n;
    }

    private String event(Instant start) throws Exception {
        return call(post("/api/calendar/custom"), Map.of("title", "Viva", "start", start.toString(), "end",
                start.plus(Duration.ofHours(1)).toString()), 201).get("id").asText();
    }

    private void makeDue(String table, String column, String id) {
        jdbc.update("update " + table + " set " + column + " = ? where id = ?",
                Timestamp.from(clock.now().minusSeconds(1)), UUID.fromString(id));
    }

    @Test
    void remindersFireOnceCanBeSnoozedAndFollowTheItem() throws Exception {
        Instant start = clock.now().plus(Duration.ofDays(3)).truncatedTo(ChronoUnit.MINUTES);
        String item = "CUSTOM:" + event(start);
        JsonNode saved = call(put("/api/reminders"), Map.of("itemId", item, "offsets", List.of(1440, 60)), 200);
        assertThat(saved).hasSize(2);
        assertThat(Instant.parse(saved.get(0).get("fireAt").asText())).isEqualTo(start.minus(Duration.ofDays(1)));
        call(put("/api/reminders"), Map.of("itemId", item, "offsets", List.of(10080)), 400);
        String id = saved.get(1).get("id").asText();

        makeDue("reminders", "fire_at", id);
        reminderService.fireDue();
        reminderService.fireDue();
        assertThat(count("REMINDER")).isEqualTo(1);

        // snooze from the notification, then it comes back once
        JsonNode n = call(get("/api/notifications"), null, 200).get(0);
        assertThat(n.get("sourceId").asText()).isEqualTo(id);
        assertThat(n.get("link").asText()).startsWith("/calendar?date=");
        call(post("/api/reminders/" + id + "/snooze"), Map.of("minutes", 10), 200);
        reminderService.fireDue();
        assertThat(count("REMINDER")).isEqualTo(1);
        makeDue("reminders", "snoozed_until", id);
        reminderService.fireDue();
        reminderService.fireDue();
        assertThat(count("REMINDER")).isEqualTo(2);

        // the event moves: the one-day reminder follows it
        Instant later = start.plus(Duration.ofDays(2));
        call(post("/api/calendar/move"), Map.of("eventId", item, "originalStart", start.toString(), "start",
                later.toString(), "end", later.plus(Duration.ofHours(1)).toString()), 200);
        reminderService.resync();
        JsonNode moved = call(get("/api/reminders").param("itemId", item), null, 200);
        assertThat(Instant.parse(moved.get(0).get("fireAt").asText())).isEqualTo(later.minus(Duration.ofDays(1)));

        // the event is deleted: due reminders stay silent
        call(delete("/api/calendar/custom/" + item.substring(7)), null, 204);
        makeDue("reminders", "fire_at", moved.get(0).get("id").asText());
        reminderService.fireDue();
        assertThat(count("REMINDER")).isEqualTo(2);

        call(TestUsers.register(mvc), delete("/api/reminders/" + id), null, 404);
        call(put("/api/reminders"), Map.of("itemId", "CUSTOM:" + UUID.randomUUID(), "offsets", List.of(10)), 404);
    }

    @Test
    void repeatingItemsAreAnnouncedForEveryOccurrence() throws Exception {
        Instant start = clock.now().plus(Duration.ofDays(1)).truncatedTo(ChronoUnit.MINUTES);
        String id = call(post("/api/calendar/custom"), Map.of("title", "Gym", "start", start.toString(), "end",
                start.plus(Duration.ofHours(1)).toString(), "recurrence", "FREQ=DAILY"), 201).get("id").asText();
        JsonNode r = call(put("/api/reminders"), Map.of("itemId", "CUSTOM:" + id + "@" + clock.toLocalDate(start),
                "offsets", List.of(30)), 200).get(0);
        assertThat(r.get("itemId").asText()).isEqualTo("CUSTOM:" + id);
        makeDue("reminders", "fire_at", r.get("id").asText());
        reminderService.fireDue();
        JsonNode next = call(get("/api/reminders"), null, 200).get(0);
        assertThat(Instant.parse(next.get("eventAt").asText())).isEqualTo(start.plus(Duration.ofDays(1)));
    }

    @Test
    void alarmsRingRepeatAndSnooze() throws Exception {
        Map<String, Object> req = new HashMap<>(Map.of("label", "Wake up", "time", "06:30", "days", List.of(1, 2, 3, 4, 5, 6, 7)));
        JsonNode daily = call(post("/api/alarms"), req, 201);
        assertThat(daily.get("urgent").asBoolean()).isTrue();
        req.put("days", List.of());
        JsonNode once = call(post("/api/alarms"), req, 201);
        req.put("days", List.of(8));
        call(post("/api/alarms"), req, 400);

        makeDue("alarms", "next_at", daily.get("id").asText());
        makeDue("alarms", "next_at", once.get("id").asText());
        alarmService.ringDue();
        alarmService.ringDue();
        assertThat(count("ALARM")).isEqualTo(2);
        for (JsonNode a : call(get("/api/alarms"), null, 200)) {
            boolean repeats = !a.get("days").isEmpty();
            assertThat(a.get("enabled").asBoolean()).isEqualTo(repeats);
            assertThat(a.get("nextAt").isNull()).isEqualTo(!repeats);
        }

        String id = once.get("id").asText();
        call(post("/api/alarms/" + id + "/snooze"), Map.of("minutes", 5), 200);
        makeDue("alarms", "snoozed_until", id);
        alarmService.ringDue();
        assertThat(count("ALARM")).isEqualTo(3);

        // an alarm missed during a long downtime does not ring hours later
        jdbc.update("update alarms set next_at = ? where id = ?", Timestamp.from(clock.now().minus(Duration.ofHours(3))),
                UUID.fromString(daily.get("id").asText()));
        alarmService.ringDue();
        assertThat(count("ALARM")).isEqualTo(3);
        call(TestUsers.register(mvc), delete("/api/alarms/" + id), null, 404);
        call(delete("/api/alarms/" + id), null, 204);
    }

    @Test
    void preferencesControlTypesAndQuietHours() throws Exception {
        JsonNode prefs = call(get("/api/notification-preferences"), null, 200);
        assertThat(prefs.get("quietFollowsSleep").asBoolean()).isTrue();
        assertThat(prefs.get("types")).hasSizeGreaterThanOrEqualTo(9);

        Map<String, Object> req = new HashMap<>(Map.of("quietEnabled", true, "quietFollowsSleep", false,
                "dailySummary", true, "summaryTime", "06:45", "types",
                List.of(Map.of("type", "GROUP_INVITE", "enabled", false, "push", false, "email", false))));
        call(put("/api/notification-preferences"), req, 400);
        req.put("quietStart", "22:00");
        req.put("quietEnd", "05:30");
        JsonNode saved = call(put("/api/notification-preferences"), req, 200);
        assertThat(saved.get("quietStart").asText()).startsWith("22:00");
        assertThat(saved.get("dailySummary").asBoolean()).isTrue();

        assertThat(notificationService.notify(user.id(), "GROUP_INVITE", Notification.Severity.INFO, "x", "y", null).id())
                .isNull();
        notificationService.notify(user.id(), "BILL_REMINDER", Notification.Severity.INFO, "x", "y".repeat(900), null);
        assertThat(count("GROUP_INVITE")).isZero();
        assertThat(count("BILL_REMINDER")).isEqualTo(1);
        call(post("/api/notifications/read-all"), null, 204);
        assertThat(call(get("/api/notifications/unread-count"), null, 200).get("count").asInt()).isZero();
    }

    @Test
    void pushSubscriptionsAreCheckedAndBelongToTheLastUser() throws Exception {
        assertThat(call(get("/api/push/public-key"), null, 200).get("publicKey").asText()).hasSize(87);
        String endpoint = "https://fcm.googleapis.com/fcm/send/" + UUID.randomUUID();
        Map<String, Object> req = new HashMap<>(Map.of("endpoint", endpoint, "p256dh", P256DH, "auth",
                "BTBZMqHH6r4Tts7J_aSIgg"));
        call(post("/api/push/subscriptions"), req, 204);
        TestUser other = TestUsers.register(mvc);
        call(other, post("/api/push/subscriptions"), req, 204);
        assertThat(jdbc.queryForList("select user_id from push_subscriptions where endpoint = ?", UUID.class, endpoint))
                .containsExactly(other.id());
        // only the owner can remove it
        call(post("/api/push/subscriptions/remove"), Map.of("endpoint", endpoint), 204);
        assertThat(jdbc.queryForObject("select count(*) from push_subscriptions where endpoint = ?", Integer.class,
                endpoint)).isEqualTo(1);
        call(other, post("/api/push/subscriptions/remove"), Map.of("endpoint", endpoint), 204);

        req.put("endpoint", "https://internal.example.com/x");
        call(post("/api/push/subscriptions"), req, 400);
        req.put("endpoint", endpoint);
        req.put("p256dh", "AAAA");
        call(post("/api/push/subscriptions"), req, 400);
    }
}
