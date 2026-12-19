package com.dayora.auth.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.common.event.EntityChangePublisher;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

/** Personalisation captured during onboarding (E01-06) and editable later (E01-07). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "user_profiles")
public class UserProfile extends UserOwnedEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "user_type")
    private UserType userType;

    @Enumerated(EnumType.STRING)
    @Column(name = "income_type")
    private IncomeType incomeType;

    /** Day of month the salary / allowance arrives (1-31). */
    @Column(name = "payday_day")
    private Integer paydayDay;

    @Column(nullable = false, length = 3)
    private String currency = "LKR";

    @Column(name = "sleep_start")
    private LocalTime sleepStart;

    @Column(name = "sleep_end")
    private LocalTime sleepEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_study_time")
    private StudyTime preferredStudyTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Theme theme = Theme.SYSTEM;

    @Column(name = "notify_budget_alerts", nullable = false)
    private boolean notifyBudgetAlerts = true;

    @Column(name = "notify_bill_reminders", nullable = false)
    private boolean notifyBillReminders = true;

    @Column(name = "notify_email", nullable = false)
    private boolean notifyEmail = false;

    /** Which parts of the app the user sees in the sidebar and dashboard. */
    @Convert(converter = AreasConverter.class)
    @Column(nullable = false, length = 100)
    private Set<Area> areas = EnumSet.allOf(Area.class);

    @Column(name = "onboarding_completed", nullable = false)
    private boolean onboardingCompleted = false;

    public enum UserType { STUDENT, WORKER, BOTH }

    public enum IncomeType { ALLOWANCE, SALARY, PART_TIME, SCHOLARSHIP, OTHER }

    public enum StudyTime { MORNING, AFTERNOON, EVENING, NIGHT }

    public enum Theme { LIGHT, DARK, SYSTEM }

    /** Areas of the app a user can switch on or off. */
    public enum Area {
        STUDY, WORK, PERSONAL, MONEY;

        public static final String ALL_CSV = "STUDY,WORK,PERSONAL,MONEY";

        /** Sensible starting areas for a user type picked during onboarding. */
        public static Set<Area> defaultsFor(UserType type) {
            if (type == null) return EnumSet.allOf(Area.class);
            return switch (type) {
                case STUDENT -> EnumSet.of(STUDY, PERSONAL, MONEY);
                case WORKER -> EnumSet.of(WORK, PERSONAL, MONEY);
                case BOTH -> EnumSet.allOf(Area.class);
            };
        }
    }
}
