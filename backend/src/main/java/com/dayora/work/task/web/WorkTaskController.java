package com.dayora.work.task.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.work.task.domain.WorkTask;
import com.dayora.work.task.service.WorkTaskService;
import com.dayora.work.task.service.WorkTaskService.DoneRequest;
import com.dayora.work.task.service.WorkTaskService.MoveRequest;
import com.dayora.work.task.service.WorkTaskService.ProjectDto;
import com.dayora.work.task.service.WorkTaskService.ProjectRequest;
import com.dayora.work.task.service.WorkTaskService.QuadrantRequest;
import com.dayora.work.task.service.WorkTaskService.SubtaskRequest;
import com.dayora.work.task.service.WorkTaskService.TaskDto;
import com.dayora.work.task.service.WorkTaskService.TaskFilter;
import com.dayora.work.task.service.WorkTaskService.TaskRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Work tasks and projects")
@RestController
@RequestMapping("/api")
public class WorkTaskController {

    private final WorkTaskService service;

    public WorkTaskController(WorkTaskService service) {
        this.service = service;
    }

    @GetMapping("/projects")
    public List<ProjectDto> projects(@RequestParam(defaultValue = "false") boolean archived) {
        return service.listProjects(CurrentUser.id(), archived);
    }

    @PostMapping("/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto createProject(@Valid @RequestBody ProjectRequest req) {
        return service.createProject(CurrentUser.id(), req);
    }

    @PutMapping("/projects/{id}")
    public ProjectDto updateProject(@PathVariable UUID id, @Valid @RequestBody ProjectRequest req) {
        return service.updateProject(CurrentUser.id(), id, req);
    }

    @PostMapping("/projects/{id}/archive")
    public ProjectDto archive(@PathVariable UUID id) {
        return service.setArchived(CurrentUser.id(), id, true);
    }

    @PostMapping("/projects/{id}/unarchive")
    public ProjectDto unarchive(@PathVariable UUID id) {
        return service.setArchived(CurrentUser.id(), id, false);
    }

    @DeleteMapping("/projects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProject(@PathVariable UUID id) {
        service.deleteProject(CurrentUser.id(), id);
    }

    @GetMapping("/tasks")
    public List<TaskDto> tasks(@RequestParam(required = false) UUID projectId,
                               @RequestParam(required = false) WorkTask.Status status,
                               @RequestParam(required = false) WorkTask.Priority priority,
                               @RequestParam(required = false) String tag,
                               @RequestParam(required = false) String q,
                               @RequestParam(required = false) String due,
                               @RequestParam(required = false) String sort) {
        return service.listTasks(CurrentUser.id(), new TaskFilter(projectId, status, priority, tag, q, due, sort));
    }

    @GetMapping("/tasks/{id}")
    public TaskDto task(@PathVariable UUID id) {
        return service.getTask(CurrentUser.id(), id);
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDto create(@Valid @RequestBody TaskRequest req) {
        return service.createTask(CurrentUser.id(), req);
    }

    @PutMapping("/tasks/{id}")
    public TaskDto update(@PathVariable UUID id, @Valid @RequestBody TaskRequest req) {
        return service.updateTask(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.deleteTask(CurrentUser.id(), id);
    }

    @PostMapping("/tasks/{id}/move")
    public TaskDto move(@PathVariable UUID id, @Valid @RequestBody MoveRequest req) {
        return service.move(CurrentUser.id(), id, req);
    }

    @PostMapping("/tasks/{id}/quadrant")
    public TaskDto quadrant(@PathVariable UUID id, @Valid @RequestBody QuadrantRequest req) {
        return service.setQuadrant(CurrentUser.id(), id, req.quadrant());
    }

    @PostMapping("/tasks/{id}/subtasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDto addSubtask(@PathVariable UUID id, @Valid @RequestBody SubtaskRequest req) {
        return service.addSubtask(CurrentUser.id(), id, req);
    }

    @PostMapping("/tasks/{id}/done")
    public TaskDto done(@PathVariable UUID id, @RequestBody DoneRequest req) {
        return service.setDone(CurrentUser.id(), id, req.done());
    }
}
