package com.dayora.personal.web;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.security.CurrentUser;
import com.dayora.personal.service.HabitService;
import com.dayora.personal.service.HabitService.CheckRequest;
import com.dayora.personal.service.HabitService.HabitDto;
import com.dayora.personal.service.HabitService.HabitRequest;
import com.dayora.personal.service.PersonalTaskService;
import com.dayora.personal.service.PersonalTaskService.StatsDto;
import com.dayora.personal.service.PersonalTaskService.TaskDto;
import com.dayora.personal.service.PersonalTaskService.TaskRequest;
import com.dayora.personal.service.PersonalTaskService.View;
import com.dayora.personal.service.RoutineService;
import com.dayora.personal.service.RoutineService.InstanceDto;
import com.dayora.personal.service.RoutineService.RoutineDto;
import com.dayora.personal.service.RoutineService.RoutineRequest;
import com.dayora.personal.service.ShoppingService;
import com.dayora.personal.service.ShoppingService.BuyRequest;
import com.dayora.personal.service.ShoppingService.ItemDto;
import com.dayora.personal.service.ShoppingService.ItemRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Tag(name = "Personal to-dos, routines, habits and shopping")
@RestController
@RequestMapping("/api")
public class PersonalController {

    private final PersonalTaskService tasks;
    private final RoutineService routines;
    private final HabitService habits;
    private final ShoppingService shopping;

    public PersonalController(PersonalTaskService tasks, RoutineService routines, HabitService habits, ShoppingService shopping) {
        this.tasks = tasks;
        this.routines = routines;
        this.habits = habits;
        this.shopping = shopping;
    }

    // ---- to-dos (E17-01, E17-02)

    @GetMapping("/personal-tasks")
    public List<TaskDto> tasks(@RequestParam(defaultValue = "all") String view) {
        View v;
        try {
            v = View.valueOf(view.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("BAD_VIEW", "view must be today, week, all or done.");
        }
        return tasks.list(CurrentUser.id(), v);
    }

    @GetMapping("/personal-tasks/stats")
    public StatsDto stats(@RequestParam(defaultValue = "14") int days) {
        return tasks.stats(CurrentUser.id(), days);
    }

    @PostMapping("/personal-tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDto createTask(@Valid @RequestBody TaskRequest req) {
        return tasks.create(CurrentUser.id(), req);
    }

    @PutMapping("/personal-tasks/{id}")
    public TaskDto updateTask(@PathVariable UUID id, @Valid @RequestBody TaskRequest req) {
        return tasks.update(CurrentUser.id(), id, req);
    }

    @PostMapping("/personal-tasks/{id}/done")
    public TaskDto done(@PathVariable UUID id, @RequestBody DoneRequest req) {
        return tasks.setDone(CurrentUser.id(), id, req.done());
    }

    @DeleteMapping("/personal-tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(@PathVariable UUID id) {
        tasks.delete(CurrentUser.id(), id);
    }

    public record DoneRequest(boolean done) {
    }

    // ---- routines (E17-03)

    @GetMapping("/routines")
    public List<RoutineDto> routines() {
        return routines.list(CurrentUser.id());
    }

    @GetMapping("/routines/today")
    public List<InstanceDto> today(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return routines.day(CurrentUser.id(), date);
    }

    @PostMapping("/routines")
    @ResponseStatus(HttpStatus.CREATED)
    public RoutineDto createRoutine(@Valid @RequestBody RoutineRequest req) {
        return routines.create(CurrentUser.id(), req);
    }

    @PutMapping("/routines/{id}")
    public RoutineDto updateRoutine(@PathVariable UUID id, @Valid @RequestBody RoutineRequest req) {
        return routines.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/routines/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRoutine(@PathVariable UUID id) {
        routines.delete(CurrentUser.id(), id);
    }

    @PostMapping("/routine-instances/{id}/steps/{stepId}")
    public InstanceDto checkStep(@PathVariable UUID id, @PathVariable UUID stepId, @RequestBody RoutineService.CheckRequest req) {
        return routines.check(CurrentUser.id(), id, stepId, req.done());
    }

    // ---- habits (E17-04)

    @GetMapping("/habits")
    public List<HabitDto> habits() {
        return habits.list(CurrentUser.id());
    }

    @PostMapping("/habits")
    @ResponseStatus(HttpStatus.CREATED)
    public HabitDto createHabit(@Valid @RequestBody HabitRequest req) {
        return habits.create(CurrentUser.id(), req);
    }

    @PutMapping("/habits/{id}")
    public HabitDto updateHabit(@PathVariable UUID id, @Valid @RequestBody HabitRequest req) {
        return habits.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/habits/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteHabit(@PathVariable UUID id) {
        habits.delete(CurrentUser.id(), id);
    }

    @PostMapping("/habits/{id}/check")
    public HabitDto check(@PathVariable UUID id, @Valid @RequestBody CheckRequest req) {
        return habits.check(CurrentUser.id(), id, req);
    }

    // ---- shopping list (E17-05)

    @GetMapping("/shopping-items")
    public List<ItemDto> items() {
        return shopping.list(CurrentUser.id());
    }

    @PostMapping("/shopping-items")
    @ResponseStatus(HttpStatus.CREATED)
    public ItemDto addItem(@Valid @RequestBody ItemRequest req) {
        return shopping.add(CurrentUser.id(), req);
    }

    @PutMapping("/shopping-items/{id}")
    public ItemDto updateItem(@PathVariable UUID id, @Valid @RequestBody ItemRequest req) {
        return shopping.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/shopping-items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(@PathVariable UUID id) {
        shopping.delete(CurrentUser.id(), id);
    }

    @PostMapping("/shopping-items/{id}/buy")
    public ItemDto buy(@PathVariable UUID id, @Valid @RequestBody BuyRequest req) {
        return shopping.buy(CurrentUser.id(), id, req);
    }

    @PostMapping("/shopping-items/{id}/unbuy")
    public ItemDto unbuy(@PathVariable UUID id) {
        return shopping.unbuy(CurrentUser.id(), id);
    }

    @DeleteMapping("/shopping-items/bought")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearBought() {
        shopping.clearBought(CurrentUser.id());
    }
}
