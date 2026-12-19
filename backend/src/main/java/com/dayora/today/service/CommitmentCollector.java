package com.dayora.today.service;

import com.dayora.auth.UserDirectory;
import com.dayora.auth.domain.UserProfile;
import com.dayora.auth.domain.UserProfile.Area;
import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.Category;
import com.dayora.calendar.model.SourceType;
import com.dayora.common.time.AppClock;
import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.recurring.dto.RecurringDtos.BillDto;
import com.dayora.finance.recurring.service.RecurringService;
import com.dayora.personal.domain.PersonalTask;
import com.dayora.personal.service.PersonalTaskService;
import com.dayora.study.assessment.service.AssessmentService;
import com.dayora.study.assessment.service.AssessmentService.DeadlineDto;
import com.dayora.work.task.domain.WorkTask;
import com.dayora.work.task.service.WorkTaskService;
import com.dayora.work.task.service.WorkTaskService.TaskDto;
import com.dayora.work.task.service.WorkTaskService.TaskFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Gathers the user's open tasks, deadlines and bills from every module. A module that fails is skipped, and areas
 * the user switched off are left out. Call it without a transaction (see {@code CalendarService.collect}).
 */
@Component
public class CommitmentCollector {

    private static final Logger log = LoggerFactory.getLogger(CommitmentCollector.class);

    private final WorkTaskService workTasks;
    private final PersonalTaskService personalTasks;
    private final AssessmentService assessments;
    private final RecurringService recurring;
    private final UserDirectory users;
    private final AppClock clock;

    public CommitmentCollector(WorkTaskService workTasks, PersonalTaskService personalTasks,
                               AssessmentService assessments, RecurringService recurring, UserDirectory users,
                               AppClock clock) {
        this.workTasks = workTasks;
        this.personalTasks = personalTasks;
        this.assessments = assessments;
        this.recurring = recurring;
        this.users = users;
        this.clock = clock;
    }

    /** Everything open: tasks with or without a deadline, and deadlines, exams and bills in the next N days. */
    public List<Commitment> open(UUID userId, int days) {
        Set<Area> areas = areas(userId);
        List<Commitment> out = new ArrayList<>();
        if (areas.contains(Area.WORK)) {
            add(out, "work tasks", () -> workTasks.listTasks(userId,
                            new TaskFilter(null, null, null, null, null, null, "due")).stream()
                    .filter(t -> t.status() != WorkTask.Status.DONE).map(this::workTask));
        }
        if (areas.contains(Area.PERSONAL)) {
            add(out, "to-dos", () -> personalTasks.list(userId, PersonalTaskService.View.ALL).stream()
                    .map(this::personalTask));
        }
        if (areas.contains(Area.STUDY)) {
            add(out, "deadlines", () -> assessments.deadlines(userId, days).stream().map(this::deadline));
        }
        if (areas.contains(Area.MONEY)) {
            add(out, "bills", () -> {
                var bills = recurring.upcoming(userId, days);
                return Stream.concat(bills.overdue().stream(), bills.upcoming().stream())
                        .filter(b -> b.direction() == RecurringItem.Direction.EXPENSE).map(this::bill);
            });
        }
        return out;
    }

    public Set<Area> areas(UUID userId) {
        return users.profile(userId).map(UserProfile::getAreas).filter(a -> !a.isEmpty())
                .orElse(EnumSet.allOf(Area.class));
    }

    /** True when the calendar category belongs to an area the user has switched on. */
    public static boolean visible(Category category, Set<Area> areas) {
        return switch (category) {
            case STUDY -> areas.contains(Area.STUDY);
            case WORK -> areas.contains(Area.WORK);
            case PERSONAL -> areas.contains(Area.PERSONAL);
            case FINANCE -> areas.contains(Area.MONEY);
            case OTHER -> true;
        };
    }

    private static void add(List<Commitment> out, String what, Supplier<Stream<Commitment>> source) {
        try {
            out.addAll(source.get().toList());
        } catch (RuntimeException ex) {
            log.warn("Could not read {}: {}", what, ex.toString());
        }
    }

    private Commitment workTask(TaskDto t) {
        double importance = switch (t.priority()) {
            case URGENT -> 1;
            case HIGH -> 0.8;
            case MEDIUM -> 0.5;
            case LOW -> 0.2;
        };
        String label = switch (t.priority()) {
            case URGENT -> "Urgent priority";
            case HIGH -> "High priority";
            case MEDIUM -> "Medium priority";
            case LOW -> "Low priority";
        };
        if (t.important() && importance < 0.8) {
            importance = 0.8;
            label = "Marked important";
        }
        return new Commitment(CalendarItem.idOf(SourceType.WORK_TASK, t.id(), null), SourceType.WORK_TASK, t.title(),
                t.project() == null ? null : t.project().name(), t.project() == null ? null : t.project().color(),
                t.dueAt(), true, importance, label, null, "/tasks");
    }

    private Commitment personalTask(PersonalTaskService.TaskDto t) {
        boolean health = t.category() == PersonalTask.Category.HEALTH;
        return new Commitment(CalendarItem.idOf(SourceType.PERSONAL_TASK, t.id(), null), SourceType.PERSONAL_TASK,
                t.title(), null, null,
                t.dueDate() == null ? null : t.dueTime() == null ? clock.startOfDay(t.dueDate())
                        : t.dueDate().atTime(t.dueTime()).atZone(clock.zone()).toInstant(),
                t.dueTime() != null, health ? 0.7 : 0.4, health ? "Health" : "Personal to-do", null, "/todos");
    }

    private Commitment deadline(DeadlineDto d) {
        boolean exam = "EXAM".equals(d.kind());
        SourceType type = exam ? SourceType.EXAM : SourceType.ASSIGNMENT;
        double weight = d.weight() == null ? 0 : d.weight().min(BigDecimal.valueOf(40)).doubleValue() / 40;
        double importance = (exam ? 0.6 : 0.5) + (exam ? 0.4 : 0.5) * weight;
        String label = weight == 0 ? (exam ? "Exam" : "Assignment")
                : "Worth " + d.weight().stripTrailingZeros().toPlainString() + "% of the module";
        return new Commitment(CalendarItem.idOf(type, d.id(), null), type, d.title(),
                d.module() == null ? null : d.module().code(), d.module() == null ? null : d.module().color(),
                d.dueAt(), true, importance, label, null, "/assignments");
    }

    private Commitment bill(BillDto b) {
        return new Commitment(CalendarItem.idOf(SourceType.BILL, b.id(), null), SourceType.BILL, b.name(), null,
                b.categoryColor(), clock.startOfDay(b.dueDate()), false, 0.7, "Payment", b.amount(),
                "/bills?bill=" + b.id());
    }
}
