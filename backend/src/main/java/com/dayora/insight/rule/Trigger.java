package com.dayora.insight.rule;

/** What happened, and so which rules are checked again (E21-03). */
public enum Trigger {
    /** A transaction was added, changed or deleted. */
    TRANSACTION,
    BUDGET,
    /** A recurring payment or one of its bills changed. */
    BILL,
    SAVINGS,
    /** A task, assignment or exam changed. */
    TASK,
    CALENDAR,
    /** Every morning: deadlines come closer even when nothing changes. */
    DAILY,
    /** The nightly analytics job (E23-05). */
    ANALYTICS
}
