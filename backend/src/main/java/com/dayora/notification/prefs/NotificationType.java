package com.dayora.notification.prefs;

/** Notification types the user can switch on or off (E19-06). Unknown types are always delivered in the app. */
public enum NotificationType {
    REMINDER("Reminders", "Reminders you set on tasks, events, deadlines and bills"),
    ALARM("Alarms", "Alarms from the clock page"),
    BILL_REMINDER("Bill reminders", "Bills that are due soon or overdue"),
    BUDGET_ALERT("Budget alerts", "When a budget is nearly used up or exceeded"),
    MEETING_REMINDER("Meeting reminders", "Before a meeting starts"),
    PERSONAL_TASK_REMINDER("To-do reminders", "Before a personal task is due"),
    CALENDAR_CONFLICT("Schedule clashes", "When two items on your calendar overlap"),
    GROUP_INVITE("Group invites", "When someone adds you to a shared expense group"),
    INSIGHT("Smart insights", "Advice from the Life Balance Engine");

    private final String label;
    private final String description;

    NotificationType(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }
}
