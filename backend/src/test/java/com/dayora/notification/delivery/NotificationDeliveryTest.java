package com.dayora.notification.delivery;

import com.dayora.auth.UserDirectory;
import com.dayora.auth.UserDirectory.UserSummary;
import com.dayora.common.time.AppClock;
import com.dayora.notification.Notification.Severity;
import com.dayora.notification.NotificationService.NotificationDto;
import com.dayora.notification.live.LiveUpdates;
import com.dayora.notification.prefs.NotificationPreferenceService;
import com.dayora.notification.prefs.NotificationPreferenceService.Channels;
import com.dayora.notification.prefs.QuietHours;
import com.dayora.notification.push.PushService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which channel gets a notification, by type settings and quiet hours (E19-04 .. E19-06). */
class NotificationDeliveryTest {

    private static final UUID USER = UUID.randomUUID();

    private final NotificationPreferenceService prefs = mock(NotificationPreferenceService.class);
    private final PushService push = mock(PushService.class);
    private final NotificationMailer mailer = mock(NotificationMailer.class);
    private final LiveUpdates live = mock(LiveUpdates.class);
    private final UserDirectory users = mock(UserDirectory.class);

    @BeforeEach
    void setUp() {
        when(prefs.quietHours(USER)).thenReturn(new QuietHours(true, LocalTime.of(23, 0), LocalTime.of(6, 0)));
        when(prefs.setting(eq(USER), anyString())).thenReturn(new Channels(true, true, true));
        when(users.summaries(any())).thenReturn(Map.of(USER, new UserSummary(USER, "Nimal", "n@test.lk")));
    }

    /** @param utc 20:00 UTC is 01:30 in Colombo (quiet), 06:00 UTC is 11:30 (not quiet) */
    private void deliver(String type, Severity severity, String utc) {
        AppClock clock = AppClock.fixed(Instant.parse("2026-12-19T" + utc + ":00Z"), ZoneId.of("Asia/Colombo"));
        new NotificationDelivery(prefs, push, mailer, live, users, clock).deliver(USER,
                new NotificationDto(UUID.randomUUID(), type, severity, "Title", "Body", "/x", false, clock.now(), null, null));
    }

    @Test
    void usesEveryChannelDuringTheDay() {
        deliver("REMINDER", Severity.INFO, "06:00");
        verify(push).send(eq(USER), any(), eq(false));
        verify(mailer).send(eq("n@test.lk"), eq("Title"), anyString(), eq("/x"));
        verify(live).publish(eq(USER), eq("NOTIFICATION"), any());
    }

    @Test
    void quietHoursOnlyUpdateTheOpenApp() {
        deliver("BUDGET_ALERT", Severity.CRITICAL, "20:00");
        deliver("ALARM", Severity.INFO, "20:00");
        verify(push, never()).send(any(), any(), eq(true));
        verify(push, never()).send(any(), any(), eq(false));
        verify(mailer, never()).send(any(), any(), any(), any());
    }

    @Test
    void urgentAlarmsBypassQuietHours() {
        deliver("ALARM", Severity.CRITICAL, "20:00");
        verify(push).send(eq(USER), any(), eq(true));
    }

    @Test
    void respectsTheChannelsOfTheType() {
        when(prefs.setting(USER, "REMINDER")).thenReturn(new Channels(true, false, false));
        deliver("REMINDER", Severity.INFO, "06:00");
        verify(push, never()).send(any(), any(), eq(false));
        verify(mailer, never()).send(any(), any(), any(), any());
    }
}
