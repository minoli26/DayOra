package com.dayora.calendar.model;

/** Where a calendar item comes from. The category decides its colour group and filter. */
public enum SourceType {
    LECTURE(Category.STUDY),
    EXAM(Category.STUDY),
    ASSIGNMENT(Category.STUDY),
    STUDY_SESSION(Category.STUDY),
    MEETING(Category.WORK),
    SHIFT(Category.WORK),
    WORK_TASK(Category.WORK),
    PERSONAL_TASK(Category.PERSONAL),
    ROUTINE(Category.PERSONAL),
    BILL(Category.FINANCE),
    INCOME(Category.FINANCE),
    CUSTOM(Category.OTHER);

    private final Category category;

    SourceType(Category category) {
        this.category = category;
    }

    public Category category() {
        return category;
    }
}
