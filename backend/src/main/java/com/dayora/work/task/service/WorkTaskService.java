package com.dayora.work.task.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.work.task.domain.Project;
import com.dayora.work.task.domain.WorkTask;
import com.dayora.work.task.repository.ProjectRepository;
import com.dayora.work.task.repository.WorkTaskRepository;
import com.dayora.work.task.service.TaskRules.Quadrant;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** E15: projects, work tasks, subtasks, Kanban moves and the Eisenhower matrix. */
@Service
public class WorkTaskService {

    public static final String DEFAULT_COLOR = "#6366f1";

    private final ProjectRepository projects;
    private final WorkTaskRepository tasks;
    private final AppClock clock;

    public WorkTaskService(ProjectRepository projects, WorkTaskRepository tasks, AppClock clock) {
        this.projects = projects;
        this.tasks = tasks;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- DTOs

    public record ProjectRequest(@NotBlank @Size(max = 100) String name, @Size(max = 2000) String description,
                                 @Pattern(regexp = "^#[0-9a-fA-F]{6}$") String color, LocalDate deadline) {
    }

    public record ProjectDto(UUID id, String name, String description, String color, LocalDate deadline,
                             boolean archived, long totalTasks, long doneTasks, int progress, long overdueTasks) {
    }

    public record ProjectRef(UUID id, String name, String color) {
    }

    public record TaskRequest(@NotBlank @Size(max = 150) String title, @Size(max = 5000) String description,
                              UUID projectId, WorkTask.Priority priority, WorkTask.Status status, Instant dueAt,
                              @Min(1) @Max(10_000) Integer estimateMinutes, @Size(max = TaskRules.MAX_TAGS) List<String> tags,
                              Boolean important, Boolean urgent) {
    }

    public record SubtaskRequest(@NotBlank @Size(max = 150) String title) {
    }

    public record MoveRequest(@NotNull WorkTask.Status status, @PositiveOrZero Integer index) {
    }

    public record QuadrantRequest(@NotNull Quadrant quadrant) {
    }

    public record DoneRequest(boolean done) {
    }

    public record TaskDto(UUID id, ProjectRef project, UUID parentId, String title, String description,
                          WorkTask.Priority priority, WorkTask.Status status, Instant dueAt, Integer estimateMinutes,
                          List<String> tags, boolean important, Boolean urgent, boolean effectiveUrgent,
                          Quadrant quadrant, boolean overdue, int sortOrder, Instant completedAt,
                          int subtasksDone, int subtasksTotal, List<TaskDto> subtasks) {
    }

    /** Filters for the task list (E15-01). due = overdue | today | week. */
    public record TaskFilter(UUID projectId, WorkTask.Status status, WorkTask.Priority priority, String tag, String q,
                             String due, String sort) {
    }

    /** What other work epics (time tracking, E16) need to know about a task. */
    public record TaskRef(UUID id, String title, UUID projectId, String projectName, String projectColor,
                          Integer estimateMinutes, WorkTask.Status status) {
    }

    // ---------------------------------------------------------------- projects

    @Transactional(readOnly = true)
    public List<ProjectDto> listProjects(UUID userId, boolean archived) {
        List<Project> list = projects.findByUserIdAndArchivedOrderByNameAsc(userId, archived);
        Map<UUID, List<WorkTask>> byProject = tasks.findByUserIdAndParentIdIsNull(userId).stream()
                .filter(t -> t.getProjectId() != null)
                .collect(Collectors.groupingBy(WorkTask::getProjectId));
        Instant now = clock.now();
        return list.stream().map(p -> projectDto(p, byProject.getOrDefault(p.getId(), List.of()), now)).toList();
    }

    @Transactional
    public ProjectDto createProject(UUID userId, ProjectRequest req) {
        String name = req.name().trim();
        if (projects.existsByUserIdAndNameIgnoreCase(userId, name)) {
            throw new ConflictException("PROJECT_NAME_TAKEN", "You already have a project called " + name + ".");
        }
        Project p = new Project();
        p.setUserId(userId);
        apply(p, req, name);
        return projectDto(projects.save(p), List.of(), clock.now());
    }

    @Transactional
    public ProjectDto updateProject(UUID userId, UUID id, ProjectRequest req) {
        Project p = requireProject(userId, id);
        String name = req.name().trim();
        if (projects.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, name, id)) {
            throw new ConflictException("PROJECT_NAME_TAKEN", "You already have a project called " + name + ".");
        }
        apply(p, req, name);
        return projectDto(p, projectTasks(userId, id), clock.now());
    }

    @Transactional
    public ProjectDto setArchived(UUID userId, UUID id, boolean archived) {
        Project p = requireProject(userId, id);
        p.setArchived(archived);
        return projectDto(p, projectTasks(userId, id), clock.now());
    }

    /** Deletes the project; its tasks stay without a project (FK is ON DELETE SET NULL). */
    @Transactional
    public void deleteProject(UUID userId, UUID id) {
        Project p = requireProject(userId, id);
        tasks.findByUserId(userId).stream().filter(t -> id.equals(t.getProjectId())).forEach(t -> t.setProjectId(null));
        projects.delete(p);
    }

    private void apply(Project p, ProjectRequest req, String name) {
        p.setName(name);
        p.setDescription(blankToNull(req.description()));
        p.setColor(req.color() == null ? DEFAULT_COLOR : req.color().toLowerCase(Locale.ROOT));
        p.setDeadline(req.deadline());
    }

    private List<WorkTask> projectTasks(UUID userId, UUID projectId) {
        return tasks.findByUserIdAndParentIdIsNull(userId).stream().filter(t -> projectId.equals(t.getProjectId())).toList();
    }

    private ProjectDto projectDto(Project p, List<WorkTask> list, Instant now) {
        long done = list.stream().filter(t -> t.getStatus() == WorkTask.Status.DONE).count();
        long overdue = list.stream().filter(t -> TaskRules.overdue(t.getStatus(), t.getDueAt(), now)).count();
        return new ProjectDto(p.getId(), p.getName(), p.getDescription(), p.getColor(), p.getDeadline(), p.isArchived(),
                list.size(), done, TaskRules.progress(done, list.size()), overdue);
    }

    private Project requireProject(UUID userId, UUID id) {
        return projects.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Project"));
    }

    // ---------------------------------------------------------------- tasks

    @Transactional(readOnly = true)
    public List<TaskDto> listTasks(UUID userId, TaskFilter f) {
        Instant now = clock.now();
        LocalDate today = clock.today();
        Instant endOfToday = clock.startOfDay(today.plusDays(1));
        Instant endOfWeek = clock.startOfDay(today.plusDays(8));
        String q = f.q() == null ? null : f.q().trim().toLowerCase(Locale.ROOT);
        String tag = f.tag() == null ? null : TaskRules.tags(List.of(f.tag())).stream().findFirst().orElse(null);
        List<WorkTask> list = tasks.findByUserIdAndParentIdIsNull(userId).stream()
                .filter(t -> f.projectId() == null || f.projectId().equals(t.getProjectId()))
                .filter(t -> f.status() == null || f.status() == t.getStatus())
                .filter(t -> f.priority() == null || f.priority() == t.getPriority())
                .filter(t -> tag == null || t.getTags().contains(tag))
                .filter(t -> q == null || q.isEmpty() || contains(t.getTitle(), q) || contains(t.getDescription(), q))
                .filter(t -> f.due() == null || switch (f.due()) {
                    case "overdue" -> TaskRules.overdue(t.getStatus(), t.getDueAt(), now);
                    case "today" -> t.getDueAt() != null && t.getDueAt().isBefore(endOfToday)
                            && !t.getDueAt().isBefore(clock.startOfDay(today));
                    case "week" -> t.getDueAt() != null && t.getDueAt().isBefore(endOfWeek);
                    default -> throw new BadRequestException("BAD_DUE_FILTER", "due must be overdue, today or week.");
                })
                .sorted(comparator(f.sort()))
                .toList();
        return toDtos(userId, list, now);
    }

    @Transactional(readOnly = true)
    public TaskDto getTask(UUID userId, UUID id) {
        return toDto(userId, requireTask(userId, id));
    }

    @Transactional
    public TaskDto createTask(UUID userId, TaskRequest req) {
        WorkTask t = new WorkTask();
        t.setUserId(userId);
        WorkTask.Status status = req.status() == null ? WorkTask.Status.TODO : req.status();
        t.setSortOrder(nextSortOrder(userId, status));
        apply(userId, t, req);
        setStatus(t, status);
        return toDto(userId, tasks.save(t));
    }

    @Transactional
    public TaskDto updateTask(UUID userId, UUID id, TaskRequest req) {
        WorkTask t = requireTask(userId, id);
        apply(userId, t, req);
        if (req.status() != null && req.status() != t.getStatus()) {
            if (t.getParentId() == null) {
                t.setSortOrder(nextSortOrder(userId, req.status()));
            }
            setStatus(t, req.status());
        }
        return toDto(userId, t);
    }

    @Transactional
    public void deleteTask(UUID userId, UUID id) {
        tasks.delete(requireTask(userId, id));
    }

    /** Kanban drag and drop: change the column and place the card at {@code index} (end when null) (E15-03). */
    @Transactional
    public TaskDto move(UUID userId, UUID id, MoveRequest req) {
        WorkTask t = requireTask(userId, id);
        if (t.getParentId() != null) {
            throw new BadRequestException("SUBTASK_NOT_ON_BOARD", "Subtasks are ticked off, not moved on the board.");
        }
        List<WorkTask> lane = new ArrayList<>(tasks.findByUserIdAndParentIdIsNullAndStatusOrderBySortOrderAsc(userId, req.status()));
        lane.removeIf(x -> x.getId().equals(t.getId()));
        int index = req.index() == null ? lane.size() : Math.min(req.index(), lane.size());
        lane.add(index, t);
        for (int i = 0; i < lane.size(); i++) {
            lane.get(i).setSortOrder(i);
        }
        setStatus(t, req.status());
        return toDto(userId, t);
    }

    /** Eisenhower matrix drag: sets importance and an explicit urgent flag (E15-05). */
    @Transactional
    public TaskDto setQuadrant(UUID userId, UUID id, Quadrant q) {
        WorkTask t = requireTask(userId, id);
        t.setImportant(TaskRules.importantOf(q));
        t.setUrgent(TaskRules.urgentOf(q));
        return toDto(userId, t);
    }

    @Transactional
    public TaskDto addSubtask(UUID userId, UUID parentId, SubtaskRequest req) {
        WorkTask parent = requireTask(userId, parentId);
        if (parent.getParentId() != null) {
            throw new BadRequestException("NESTED_SUBTASK", "Subtasks cannot have their own subtasks.");
        }
        int order = tasks.findByParentIdInOrderBySortOrderAscCreatedAtAsc(List.of(parentId)).size();
        WorkTask s = new WorkTask();
        s.setUserId(userId);
        s.setParentId(parentId);
        s.setProjectId(parent.getProjectId());
        s.setTitle(req.title().trim());
        s.setPriority(parent.getPriority());
        s.setSortOrder(order);
        tasks.save(s);
        if (parent.getStatus() == WorkTask.Status.DONE) {
            setStatus(parent, WorkTask.Status.IN_PROGRESS);
        }
        return toDto(userId, parent);
    }

    /** Tick a task or subtask off (or back on). Ticking a subtask starts a "To do" parent (E15-04). */
    @Transactional
    public TaskDto setDone(UUID userId, UUID id, boolean done) {
        WorkTask t = requireTask(userId, id);
        setStatus(t, done ? WorkTask.Status.DONE : WorkTask.Status.TODO);
        if (t.getParentId() != null) {
            WorkTask parent = requireTask(userId, t.getParentId());
            if (done && parent.getStatus() == WorkTask.Status.TODO) {
                setStatus(parent, WorkTask.Status.IN_PROGRESS);
            }
        }
        return toDto(userId, t);
    }

    // ---------------------------------------------------------------- for other epics

    @Transactional(readOnly = true)
    public List<TaskRef> taskRefs(UUID userId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return refs(userId, tasks.findByUserIdAndIdIn(userId, ids));
    }

    /** Top-level tasks that are not done, for pickers in other work screens. */
    @Transactional(readOnly = true)
    public List<TaskRef> openTaskRefs(UUID userId) {
        return refs(userId, tasks.findByUserIdAndParentIdIsNull(userId).stream()
                .filter(t -> t.getStatus() != WorkTask.Status.DONE)
                .sorted(comparator("due")).toList());
    }

    @Transactional(readOnly = true)
    public List<ProjectRef> projectRefs(UUID userId) {
        return projects.findByUserIdOrderByNameAsc(userId).stream()
                .map(p -> new ProjectRef(p.getId(), p.getName(), p.getColor())).toList();
    }

    private List<TaskRef> refs(UUID userId, List<WorkTask> list) {
        Map<UUID, Project> ps = projectMap(userId);
        return list.stream().map(t -> {
            Project p = t.getProjectId() == null ? null : ps.get(t.getProjectId());
            return new TaskRef(t.getId(), t.getTitle(), t.getProjectId(), p == null ? null : p.getName(),
                    p == null ? null : p.getColor(), t.getEstimateMinutes(), t.getStatus());
        }).toList();
    }

    // ---------------------------------------------------------------- helpers

    private void apply(UUID userId, WorkTask t, TaskRequest req) {
        if (req.projectId() != null) {
            requireProject(userId, req.projectId());
        }
        t.setTitle(req.title().trim());
        t.setDescription(blankToNull(req.description()));
        t.setProjectId(req.projectId());
        t.setPriority(req.priority() == null ? WorkTask.Priority.MEDIUM : req.priority());
        t.setDueAt(req.dueAt());
        t.setEstimateMinutes(req.estimateMinutes());
        t.getTags().clear();
        t.getTags().addAll(TaskRules.tags(req.tags()));
        t.setImportant(Boolean.TRUE.equals(req.important()));
        t.setUrgent(req.urgent());
    }

    private void setStatus(WorkTask t, WorkTask.Status status) {
        if (status == WorkTask.Status.DONE && t.getStatus() != WorkTask.Status.DONE) {
            t.setCompletedAt(clock.now());
        } else if (status != WorkTask.Status.DONE) {
            t.setCompletedAt(null);
        }
        t.setStatus(status);
    }

    private int nextSortOrder(UUID userId, WorkTask.Status status) {
        return tasks.findByUserIdAndParentIdIsNullAndStatusOrderBySortOrderAsc(userId, status).stream()
                .mapToInt(WorkTask::getSortOrder).max().orElse(-1) + 1;
    }

    private WorkTask requireTask(UUID userId, UUID id) {
        return tasks.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Task"));
    }

    private Map<UUID, Project> projectMap(UUID userId) {
        return projects.findByUserIdOrderByNameAsc(userId).stream().collect(Collectors.toMap(Project::getId, Function.identity()));
    }

    private TaskDto toDto(UUID userId, WorkTask t) {
        return toDtos(userId, List.of(t), clock.now()).get(0);
    }

    private List<TaskDto> toDtos(UUID userId, List<WorkTask> list, Instant now) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<UUID, Project> ps = projectMap(userId);
        Map<UUID, List<WorkTask>> subs = tasks.findByParentIdInOrderBySortOrderAscCreatedAtAsc(
                list.stream().map(WorkTask::getId).toList()).stream().collect(Collectors.groupingBy(WorkTask::getParentId));
        return list.stream().map(t -> {
            List<TaskDto> children = subs.getOrDefault(t.getId(), List.of()).stream()
                    .map(s -> dto(s, ps, now, List.of())).toList();
            return dto(t, ps, now, children);
        }).toList();
    }

    private TaskDto dto(WorkTask t, Map<UUID, Project> ps, Instant now, List<TaskDto> subtasks) {
        Project p = t.getProjectId() == null ? null : ps.get(t.getProjectId());
        boolean urgent = TaskRules.urgent(t.getUrgent(), t.getDueAt(), now);
        int done = (int) subtasks.stream().filter(s -> s.status() == WorkTask.Status.DONE).count();
        return new TaskDto(t.getId(), p == null ? null : new ProjectRef(p.getId(), p.getName(), p.getColor()),
                t.getParentId(), t.getTitle(), t.getDescription(), t.getPriority(), t.getStatus(), t.getDueAt(),
                t.getEstimateMinutes(), t.getTags().stream().sorted().toList(), t.isImportant(), t.getUrgent(), urgent,
                TaskRules.quadrant(t.isImportant(), urgent), TaskRules.overdue(t.getStatus(), t.getDueAt(), now),
                t.getSortOrder(), t.getCompletedAt(), done, subtasks.size(), subtasks);
    }

    private static Comparator<WorkTask> comparator(String sort) {
        Comparator<WorkTask> byDue = Comparator.comparing(WorkTask::getDueAt, Comparator.nullsLast(Comparator.naturalOrder()));
        Comparator<WorkTask> byCreated = Comparator.comparing(WorkTask::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
        return switch (sort == null ? "due" : sort) {
            case "priority" -> Comparator.comparing(WorkTask::getPriority, Comparator.reverseOrder()).thenComparing(byDue);
            case "created" -> byCreated;
            case "title" -> Comparator.comparing((WorkTask t) -> t.getTitle().toLowerCase(Locale.ROOT));
            case "due" -> byDue.thenComparing(WorkTask::getPriority, Comparator.reverseOrder());
            default -> throw new BadRequestException("BAD_SORT", "sort must be due, priority, created or title.");
        };
    }

    private static boolean contains(String s, String q) {
        return s != null && s.toLowerCase(Locale.ROOT).contains(q);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
