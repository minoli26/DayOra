# E19 Clock, alarms, reminders and notifications

| Item | What was built |
|------|----------------|
| E19-01 Reminders | Up to five offsets per item (at the time ... 1 week before) on anything in the calendar: tasks, events, deadlines, lectures, shifts and bills. Set them in the item's details. A repeating item is announced for every occurrence. Reminders can be snoozed from the notification. |
| E19-02 Notification centre | Bell with unread badge and a full page. Opening a notification marks it read and goes to the related item; "mark all read" clears the badge. Replaces the small bell of E03. |
| E19-03 Clock and alarms | Clock page; alarms with label, weekdays, four generated sounds and an urgent flag. An open tab rings with sound and a stop/snooze dialog; the server also sends a notification. One-time alarms switch themselves off. |
| E19-04 Email | Email on or off per notification type (the default is "Email notifications" in the profile) and an optional daily summary: today's plan plus bills and deadlines of the next 7 days. |
| E19-05 Web Push | VAPID (RFC 8292) and payload encryption (RFC 8291) with the JDK's crypto. The settings page explains what push does before the browser asks for permission. Expired devices are removed. |
| E19-06 Preferences and quiet hours | In-app, push and email per type. Quiet hours follow the sleep window from the profile unless the user sets their own. During quiet hours notifications wait in the app; only urgent alarms go through. |
| E19-07 Live updates | STOMP over WebSocket at `/ws`. The access token travels in the CONNECT frame; a client can only read its own queue and can't send. New notifications, finance changes and calendar changes refresh open tabs. |

**Tables (V22):** `reminders`, `alarms`, `notification_preferences`, `notification_type_settings`,
`push_subscriptions`, `push_server_keys`; `notifications` gets `source_type` and `source_id`.

**API:** `/api/notifications` (E03) plus `/api/reminders[/{id}[/snooze]]`, `/api/alarms[/{id}[/snooze]]`,
`/api/notification-preferences`, `/api/push/public-key`, `/api/push/subscriptions`,
`/api/push/subscriptions/remove`, `/api/push/test`.

**Jobs:** alarms every 5 seconds, reminders every minute, reminder re-sync and daily summaries every 5 minutes.

**Configuration:** `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT`. Without keys the backend creates a pair
on first use and stores it in the database. Set them in production.

**Design notes**

- Before a reminder fires, the item is looked up again. A finished or deleted item stays silent, and a moved item is
  announced for its new time. All-day items count from 09:00.
- Push endpoints come from the browser and the server posts to them, so only the push services of Google, Mozilla,
  Microsoft and Apple are accepted.
- The live broker is in memory, so it serves one backend instance. Several instances would need a shared broker.
- A push held back by quiet hours is not sent later; the notification stays unread in the app.

**For other epics:** `NotificationService.notify(...)` delivers on every channel the user chose.
`LiveUpdates.publish(userId, type, payload)` refreshes open tabs.

**Tests:** `WebPushCryptoTest` (RFC 8291 example), `ReminderPlannerTest`, `AlarmMathTest`, `QuietHoursTest`,
`NotificationDeliveryTest`, `NotificationIT`, `LiveUpdatesIT` (real WebSocket), `notifications.test.tsx`.

**Try push locally:** open `http://localhost:3000`, go to Notifications > Settings, turn push on and choose "Send a
test". Browsers allow push on `localhost` without HTTPS.
