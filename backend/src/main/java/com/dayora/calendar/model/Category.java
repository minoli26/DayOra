package com.dayora.calendar.model;

/** Colour groups of the unified calendar (E18-02): study, work, personal, finance, plus the user's own events. */
public enum Category {
    STUDY("#6366f1"),
    WORK("#d97706"),
    PERSONAL("#e11d48"),
    FINANCE("#0d9488"),
    OTHER("#64748b");

    private final String color;

    Category(String color) {
        this.color = color;
    }

    /** Default colour of the group, used when the source has no colour of its own. */
    public String color() {
        return color;
    }
}
