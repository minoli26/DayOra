package com.dayora.work.time.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.work.task.domain.WorkTask;
import com.dayora.work.task.service.WorkTaskService;
import com.dayora.work.task.service.WorkTaskService.ProjectRef;
import com.dayora.work.task.service.WorkTaskService.TaskDto;
import com.dayora.work.task.service.WorkTaskService.TaskFilter;
import com.dayora.work.time.domain.Meeting;
import com.dayora.work.time.domain.TimeEntry;
import com.dayora.work.time.domain.WorkShift;
import com.dayora.work.time.domain.WorkloadSettings;
import com.dayora.work.time.repository.MeetingRepository;
import com.dayora.work.time.repository.TimeEntryRepository;
import com.dayora.work.time.repository.WorkShiftRepository;
import com.dayora.work.time.repository.WorkloadSettingsRepository;
import com.dayora.work.time.service.ShiftMath;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Weekend café shifts, weekly client meetings and three weeks of logged work time (E00-11 + E16). */
@Component
public class WorkTimeSeedContributor implements SeedContributor {

    /** Lower than the default so the demo's busy weeks show the overload warning. */
    static final int DEMO_LIMIT_HOURS = 45;

    private final WorkTaskService workTasks;
    private final WorkShiftRepository shifts;
    private final MeetingRepository meetings;
    private final TimeEntryRepository entries;
    private final WorkloadSettingsRepository settings;

    public WorkTimeSeedContributor(WorkTaskService workTasks, WorkShiftRepository shifts, MeetingRepository meetings,
                                   TimeEntryRepository entries, WorkloadSettingsRepository settings) {
        this.workTasks = workTasks;
        this.shifts = shifts;
        this.meetings = meetings;
        this.entries = entries;
        this.settings = settings;
    }

    @Override
    public int order() {
        return 55;
    }

    @Override
    public String name() {
        return "work schedule and time";
    }

    @Override
    public void seed(SeedContext ctx) {
        WorkShift s = new WorkShift();
        s.setUserId(ctx.userId());
        s.setTitle("Café shift");
        s.setDaysMask(ShiftMath.mask(List.of(6, 7)));
        s.setStartTime(LocalTime.of(8, 0));
        s.setEndTime(LocalTime.of(14, 0));
        s.setFromDate(ctx.historyStart());
        s.setLocation("Campus café");
        s.setFixed(true);
        s.setColor("#d97706");
        shifts.save(s);

        UUID web = workTasks.projectRefs(ctx.userId()).stream().filter(p -> p.name().equals("Freelance website"))
                .map(ProjectRef::id).findFirst().orElse(null);
        LocalDate tuesday = ctx.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.TUESDAY));
        List<Meeting> ms = new ArrayList<>();
        for (int w = -4; w <= 2; w++) {
            LocalDate d = tuesday.plusWeeks(w);
            Meeting m = meeting(ctx, "Client check-in", d, LocalTime.of(18, 0), 30, web);
            m.setLink("https://meet.example.com/dayora-demo");
            m.setReminderMinutes(30);
            if (d.isBefore(ctx.today())) {
                m.setRemindedAt(m.getStartsAt().minusSeconds(1800));
            }
            ms.add(m);
        }
        Meeting review = meeting(ctx, "Website launch review", ctx.today().plusDays(9), LocalTime.of(17, 0), 60, web);
        review.setLocation("Library meeting room 2");
        review.setNotes("Bring the gallery demo and hosting quote.");
        review.setReminderMinutes(1440);
        ms.add(review);
        meetings.saveAll(ms);

        // Weekday evenings (shifts take the weekend), never overlapping, all in the past.
        List<TaskDto> tasks = workTasks.listTasks(ctx.userId(), new TaskFilter(null, null, null, null, null, null, "created"));
        Set<WorkTask.Status> worked = Set.of(WorkTask.Status.DONE, WorkTask.Status.IN_PROGRESS, WorkTask.Status.REVIEW);
        // Each worked task gets a budget of roughly its estimate; weekday evenings over the last three weeks take turns
        // across the tasks, so every recent week (including this one) has logged time.
        List<TaskDto> pool = new ArrayList<>();
        List<Long> budget = new ArrayList<>();
        for (TaskDto t : tasks) {
            if (worked.contains(t.status()) && t.estimateMinutes() != null && t.project() != null
                    && t.project().name().equals("Freelance website")) {
                double factor = 0.7 + ctx.random().nextDouble() * 0.9;
                pool.add(t);
                budget.add(Math.round(t.estimateMinutes() * factor / 15.0) * 15);
            }
        }
        List<TimeEntry> rows = new ArrayList<>();
        int next = 0;
        for (LocalDate day = ctx.today().minusDays(21); day.isBefore(ctx.today()) && !pool.isEmpty(); day = day.plusDays(1)) {
            if (day.getDayOfWeek().getValue() > 5) {
                continue;
            }
            int i = next % pool.size();
            if (budget.get(i) <= 0) {
                budget.set(i, 60L); // estimate used up: keep logging a little so the report shows overruns
            }
            TaskDto t = pool.get(i);
            long chunk = Math.min(budget.get(i), 15L * (4 + ctx.random().nextInt(5)));
            Instant start = day.atTime(19, 30).atZone(ctx.zone()).toInstant();
            TimeEntry e = new TimeEntry();
            e.setUserId(ctx.userId());
            e.setTaskId(t.id());
            e.setProjectId(t.project().id());
            e.setStartedAt(start);
            e.setEndedAt(start.plusSeconds(chunk * 60));
            e.setSource(ctx.chance(0.75) ? TimeEntry.Source.TIMER : TimeEntry.Source.MANUAL);
            rows.add(e);
            budget.set(i, budget.get(i) - chunk);
            next++;
        }
        entries.saveAll(rows);

        WorkloadSettings ws = new WorkloadSettings();
        ws.setUserId(ctx.userId());
        ws.setWeeklyLimitHours(DEMO_LIMIT_HOURS);
        settings.save(ws);
    }

    private static Meeting meeting(SeedContext ctx, String title, LocalDate day, LocalTime at, int minutes, UUID projectId) {
        Meeting m = new Meeting();
        m.setUserId(ctx.userId());
        m.setTitle(title);
        m.setStartsAt(day.atTime(at).atZone(ctx.zone()).toInstant());
        m.setEndsAt(m.getStartsAt().plusSeconds(minutes * 60L));
        m.setProjectId(projectId);
        return m;
    }
}
