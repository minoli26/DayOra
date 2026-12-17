package com.dayora.work.task.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.work.task.domain.Project;
import com.dayora.work.task.domain.WorkTask;
import com.dayora.work.task.domain.WorkTask.Priority;
import com.dayora.work.task.domain.WorkTask.Status;
import com.dayora.work.task.repository.ProjectRepository;
import com.dayora.work.task.repository.WorkTaskRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Demo work: a part-time café job, a freelance website and an archived hackathon (E00-11 + E15). */
@Component
public class WorkTaskSeedContributor implements SeedContributor {

    private final ProjectRepository projects;
    private final WorkTaskRepository tasks;

    public WorkTaskSeedContributor(ProjectRepository projects, WorkTaskRepository tasks) {
        this.projects = projects;
        this.tasks = tasks;
    }

    @Override
    public int order() {
        return 50;
    }

    @Override
    public String name() {
        return "work tasks";
    }

    @Override
    public void seed(SeedContext ctx) {
        LocalDate today = ctx.today();
        Project cafe = project(ctx, "Café shifts", "Weekend barista job at the campus café", "#f59e0b", null, false);
        Project web = project(ctx, "Freelance website", "Portfolio site for a local photographer", "#0ea5e9",
                today.plusWeeks(3), false);
        Project hack = project(ctx, "Hackathon 2026", "Team entry for the university hackathon", "#8b5cf6",
                today.minusWeeks(5), true);

        int[] order = {0};
        task(ctx, web, "Agree site map with client", Priority.HIGH, Status.DONE, at(ctx, today.minusDays(20), 18), 60, true, Set.of("client"), order);
        WorkTask design = task(ctx, web, "Design home page mock-up", Priority.HIGH, Status.DONE, at(ctx, today.minusDays(10), 20), 240, true, Set.of("design"), order);
        WorkTask gallery = task(ctx, web, "Build gallery page", Priority.HIGH, Status.IN_PROGRESS, at(ctx, today.plusDays(1), 21), 300, true, Set.of("frontend"), order);
        task(ctx, web, "Contact form with email", Priority.MEDIUM, Status.TODO, at(ctx, today.plusDays(6), 21), 120, true, Set.of("frontend"), order);
        task(ctx, web, "Send invoice for first milestone", Priority.URGENT, Status.TODO, at(ctx, today.minusDays(1), 12), 20, true, Set.of("client", "money"), order);
        task(ctx, web, "Client review of mock-ups", Priority.MEDIUM, Status.REVIEW, at(ctx, today.plusDays(3), 17), 45, false, Set.of("client"), order);
        task(ctx, web, "Compare hosting prices", Priority.LOW, Status.TODO, null, 30, false, Set.of(), order);

        task(ctx, cafe, "Swap Saturday shift with Nimal", Priority.MEDIUM, Status.TODO, at(ctx, today.plusDays(2), 10), 10, false, Set.of("shift"), order);
        task(ctx, cafe, "Food hygiene refresher quiz", Priority.HIGH, Status.TODO, at(ctx, today.plusDays(9), 23), 60, true, Set.of("training"), order);
        task(ctx, cafe, "Update availability for next month", Priority.LOW, Status.DONE, at(ctx, today.minusDays(4), 18), 15, false, Set.of("shift"), order);

        task(ctx, hack, "Pitch deck", Priority.HIGH, Status.DONE, at(ctx, today.minusWeeks(5), 9), 180, true, Set.of("slides"), order);
        task(ctx, hack, "Demo video", Priority.MEDIUM, Status.DONE, at(ctx, today.minusWeeks(5), 9), 120, false, Set.of(), order);
        task(ctx, null, "Update CV with freelance work", Priority.MEDIUM, Status.TODO, null, 60, true, Set.of("career"), order);

        sub(ctx, gallery, "Lightbox viewer", Status.DONE);
        sub(ctx, gallery, "Lazy-load images", Status.DONE);
        sub(ctx, gallery, "Mobile layout", Status.TODO);
        sub(ctx, design, "Colour palette", Status.DONE);
    }

    private Project project(SeedContext ctx, String name, String description, String color, LocalDate deadline, boolean archived) {
        Project p = new Project();
        p.setUserId(ctx.userId());
        p.setName(name);
        p.setDescription(description);
        p.setColor(color);
        p.setDeadline(deadline);
        p.setArchived(archived);
        return projects.save(p);
    }

    private WorkTask task(SeedContext ctx, Project p, String title, Priority priority, Status status, Instant dueAt,
                          int estimate, boolean important, Set<String> tags, int[] order) {
        WorkTask t = new WorkTask();
        t.setUserId(ctx.userId());
        t.setProjectId(p == null ? null : p.getId());
        t.setTitle(title);
        t.setPriority(priority);
        t.setStatus(status);
        t.setDueAt(dueAt);
        t.setEstimateMinutes(estimate);
        t.setImportant(important);
        t.getTags().addAll(tags);
        t.setSortOrder(order[0]++);
        if (status == Status.DONE) {
            t.setCompletedAt(dueAt == null ? ctx.today().atStartOfDay(ctx.zone()).toInstant() : dueAt.minusSeconds(3600L * ctx.between(2, 30, 1)));
        }
        return tasks.save(t);
    }

    private void sub(SeedContext ctx, WorkTask parent, String title, Status status) {
        WorkTask s = new WorkTask();
        s.setUserId(ctx.userId());
        s.setParentId(parent.getId());
        s.setProjectId(parent.getProjectId());
        s.setTitle(title);
        s.setPriority(parent.getPriority());
        s.setStatus(status);
        if (status == Status.DONE) {
            s.setCompletedAt(ctx.today().minusDays(ctx.between(1, 5, 1)).atTime(20, 0).atZone(ctx.zone()).toInstant());
        }
        s.setSortOrder((int) tasks.findByParentIdInOrderBySortOrderAscCreatedAtAsc(List.of(parent.getId())).size());
        tasks.save(s);
    }

    private static Instant at(SeedContext ctx, LocalDate day, int hour) {
        return day.atTime(hour, 0).atZone(ctx.zone()).toInstant();
    }

}
