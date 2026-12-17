package com.dayora.work.time.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.work.time.service.ScheduleService;
import com.dayora.work.time.service.ScheduleService.MeetingDto;
import com.dayora.work.time.service.ScheduleService.MeetingRequest;
import com.dayora.work.time.service.ScheduleService.ScheduleItem;
import com.dayora.work.time.service.ScheduleService.ShiftDto;
import com.dayora.work.time.service.ScheduleService.ShiftRequest;
import com.dayora.work.time.service.TimeService;
import com.dayora.work.time.service.TimeService.EntryDto;
import com.dayora.work.time.service.TimeService.EntryRequest;
import com.dayora.work.time.service.TimeService.StartRequest;
import com.dayora.work.time.service.TimeService.TimeReport;
import com.dayora.work.time.service.WorkloadService;
import com.dayora.work.time.service.WorkloadService.SettingsDto;
import com.dayora.work.time.service.WorkloadService.SettingsRequest;
import com.dayora.work.time.service.WorkloadService.WorkloadDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import java.util.UUID;

@Tag(name = "Work schedule, time tracking and workload")
@RestController
@RequestMapping("/api")
public class WorkTimeController {

    private final ScheduleService schedule;
    private final TimeService time;
    private final WorkloadService workload;

    public WorkTimeController(ScheduleService schedule, TimeService time, WorkloadService workload) {
        this.schedule = schedule;
        this.time = time;
        this.workload = workload;
    }

    // ---- meetings (E16-01)

    @GetMapping("/meetings")
    public List<MeetingDto> meetings(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return schedule.listMeetings(CurrentUser.id(), from, to);
    }

    @PostMapping("/meetings")
    @ResponseStatus(HttpStatus.CREATED)
    public MeetingDto createMeeting(@Valid @RequestBody MeetingRequest req) {
        return schedule.createMeeting(CurrentUser.id(), req);
    }

    @PutMapping("/meetings/{id}")
    public MeetingDto updateMeeting(@PathVariable UUID id, @Valid @RequestBody MeetingRequest req) {
        return schedule.updateMeeting(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/meetings/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMeeting(@PathVariable UUID id) {
        schedule.deleteMeeting(CurrentUser.id(), id);
    }

    // ---- shifts (E16-02)

    @GetMapping("/shifts")
    public List<ShiftDto> shifts() {
        return schedule.listShifts(CurrentUser.id());
    }

    @PostMapping("/shifts")
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftDto createShift(@Valid @RequestBody ShiftRequest req) {
        return schedule.createShift(CurrentUser.id(), req);
    }

    @PutMapping("/shifts/{id}")
    public ShiftDto updateShift(@PathVariable UUID id, @Valid @RequestBody ShiftRequest req) {
        return schedule.updateShift(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/shifts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteShift(@PathVariable UUID id) {
        schedule.deleteShift(CurrentUser.id(), id);
    }

    @GetMapping("/work-schedule")
    public List<ScheduleItem> workSchedule(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return schedule.schedule(CurrentUser.id(), from, to);
    }

    // ---- time entries (E16-03, E16-04)

    @GetMapping("/time-entries")
    public List<EntryDto> entries(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return time.list(CurrentUser.id(), from, to);
    }

    @GetMapping("/time-entries/running")
    public ResponseEntity<EntryDto> running() {
        EntryDto e = time.running(CurrentUser.id());
        return e == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(e);
    }

    @PostMapping("/time-entries/start")
    @ResponseStatus(HttpStatus.CREATED)
    public EntryDto start(@Valid @RequestBody StartRequest req) {
        return time.start(CurrentUser.id(), req);
    }

    @PostMapping("/time-entries/stop")
    public EntryDto stop() {
        return time.stop(CurrentUser.id());
    }

    @PostMapping("/time-entries")
    @ResponseStatus(HttpStatus.CREATED)
    public EntryDto createEntry(@Valid @RequestBody EntryRequest req) {
        return time.create(CurrentUser.id(), req);
    }

    @PutMapping("/time-entries/{id}")
    public EntryDto updateEntry(@PathVariable UUID id, @Valid @RequestBody EntryRequest req) {
        return time.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/time-entries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEntry(@PathVariable UUID id) {
        time.delete(CurrentUser.id(), id);
    }

    @GetMapping("/time-report")
    public TimeReport report(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return time.report(CurrentUser.id(), from, to);
    }

    // ---- workload (E16-05)

    @GetMapping("/workload")
    public WorkloadDto workload(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return workload.week(CurrentUser.id(), weekStart);
    }

    @PutMapping("/workload/settings")
    public SettingsDto settings(@Valid @RequestBody SettingsRequest req) {
        return workload.updateSettings(CurrentUser.id(), req);
    }
}
