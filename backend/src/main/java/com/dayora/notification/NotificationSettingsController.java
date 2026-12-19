package com.dayora.notification;

import com.dayora.common.security.CurrentUser;
import com.dayora.notification.alarm.AlarmService;
import com.dayora.notification.alarm.AlarmService.AlarmDto;
import com.dayora.notification.alarm.AlarmService.AlarmRequest;
import com.dayora.notification.prefs.NotificationPreferenceService;
import com.dayora.notification.prefs.NotificationPreferenceService.PreferencesDto;
import com.dayora.notification.prefs.NotificationPreferenceService.PreferencesRequest;
import com.dayora.notification.push.PushService;
import com.dayora.notification.push.PushService.SubscribeRequest;
import com.dayora.notification.push.VapidKeys;
import com.dayora.notification.reminder.ReminderService;
import com.dayora.notification.reminder.ReminderService.ReminderDto;
import com.dayora.notification.reminder.ReminderService.ReminderRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Reminders, alarms, notification preferences and push devices (E19). */
@Tag(name = "Reminders, alarms and delivery")
@RestController
@RequestMapping("/api")
public class NotificationSettingsController {

    private final ReminderService reminders;
    private final AlarmService alarms;
    private final NotificationPreferenceService preferences;
    private final PushService push;
    private final VapidKeys vapid;

    public NotificationSettingsController(ReminderService reminders, AlarmService alarms,
                                          NotificationPreferenceService preferences, PushService push,
                                          VapidKeys vapid) {
        this.reminders = reminders;
        this.alarms = alarms;
        this.preferences = preferences;
        this.push = push;
        this.vapid = vapid;
    }

    public record SnoozeRequest(@Min(1) @Max(1440) int minutes) {
    }

    public record UnsubscribeRequest(@NotBlank String endpoint) {
    }

    // ---- reminders

    @GetMapping("/reminders")
    public List<ReminderDto> reminders(@RequestParam(required = false) String itemId) {
        return reminders.list(CurrentUser.id(), itemId);
    }

    @PutMapping("/reminders")
    public List<ReminderDto> saveReminders(@Valid @RequestBody ReminderRequest req) {
        return reminders.save(CurrentUser.id(), req);
    }

    @DeleteMapping("/reminders/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReminder(@PathVariable UUID id) {
        reminders.delete(CurrentUser.id(), id);
    }

    @PostMapping("/reminders/{id}/snooze")
    public ReminderDto snoozeReminder(@PathVariable UUID id, @Valid @RequestBody SnoozeRequest req) {
        return reminders.snooze(CurrentUser.id(), id, req.minutes());
    }

    // ---- alarms

    @GetMapping("/alarms")
    public List<AlarmDto> alarms() {
        return alarms.list(CurrentUser.id());
    }

    @PostMapping("/alarms")
    @ResponseStatus(HttpStatus.CREATED)
    public AlarmDto createAlarm(@Valid @RequestBody AlarmRequest req) {
        return alarms.create(CurrentUser.id(), req);
    }

    @PutMapping("/alarms/{id}")
    public AlarmDto updateAlarm(@PathVariable UUID id, @Valid @RequestBody AlarmRequest req) {
        return alarms.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/alarms/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAlarm(@PathVariable UUID id) {
        alarms.delete(CurrentUser.id(), id);
    }

    @PostMapping("/alarms/{id}/snooze")
    public AlarmDto snoozeAlarm(@PathVariable UUID id, @Valid @RequestBody SnoozeRequest req) {
        return alarms.snooze(CurrentUser.id(), id, req.minutes());
    }

    // ---- preferences and devices

    @GetMapping("/notification-preferences")
    public PreferencesDto preferences() {
        return preferences.get(CurrentUser.id());
    }

    @PutMapping("/notification-preferences")
    public PreferencesDto savePreferences(@Valid @RequestBody PreferencesRequest req) {
        return preferences.save(CurrentUser.id(), req);
    }

    @GetMapping("/push/public-key")
    public Map<String, String> publicKey() {
        return Map.of("publicKey", vapid.publicKey());
    }

    @PostMapping("/push/subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(@Valid @RequestBody SubscribeRequest req) {
        push.subscribe(CurrentUser.id(), req);
    }

    @PostMapping("/push/subscriptions/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(@Valid @RequestBody UnsubscribeRequest req) {
        push.unsubscribe(CurrentUser.id(), req.endpoint());
    }

    /** Sends a test message to the user's devices. */
    @PostMapping("/push/test")
    public Map<String, Integer> testPush() {
        return Map.of("sent", push.send(CurrentUser.id(), Map.of("type", "TEST", "title", "DayOra notifications work",
                "body", "You will get reminders here, even when DayOra is closed.", "link", "/notifications",
                "urgent", false), false));
    }
}
