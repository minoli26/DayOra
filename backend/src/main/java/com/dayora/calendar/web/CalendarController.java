package com.dayora.calendar.web;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.MoveScope;
import com.dayora.calendar.service.CalendarService;
import com.dayora.calendar.service.CalendarService.CheckRequest;
import com.dayora.calendar.service.CalendarService.CheckResult;
import com.dayora.calendar.service.CalendarService.ClashDto;
import com.dayora.calendar.service.CalendarService.FreeSlotDto;
import com.dayora.calendar.service.CalendarService.MoveRequest;
import com.dayora.calendar.service.CalendarService.MoveResult;
import com.dayora.calendar.service.CalendarService.PreferencesDto;
import com.dayora.calendar.service.CalendarService.PreferencesRequest;
import com.dayora.calendar.service.CustomEventService;
import com.dayora.calendar.service.CustomEventService.EventDto;
import com.dayora.calendar.service.CustomEventService.EventRequest;
import com.dayora.calendar.service.FreeSlotFinder.Interval;
import com.dayora.common.security.CurrentUser;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "Calendar", description = "Unified calendar, free slots and conflicts (E18)")
@RestController
@RequestMapping("/api/calendar")
public class CalendarController {

    private final CalendarService calendar;
    private final CustomEventService custom;

    public CalendarController(CalendarService calendar, CustomEventService custom) {
        this.calendar = calendar;
        this.custom = custom;
    }

    @GetMapping("/events")
    public List<CalendarItem> events(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                     @RequestParam(defaultValue = "true") boolean filtered) {
        return calendar.events(CurrentUser.id(), from, to, filtered);
    }

    @PostMapping("/move")
    public MoveResult move(@Valid @RequestBody MoveRequest req) {
        return calendar.move(CurrentUser.id(), req);
    }

    @PostMapping("/conflicts/check")
    public CheckResult check(@Valid @RequestBody CheckRequest req) {
        return calendar.check(CurrentUser.id(), req);
    }

    @GetMapping("/conflicts")
    public List<ClashDto> conflicts(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return calendar.conflicts(CurrentUser.id(), from, to);
    }

    @GetMapping("/alternatives")
    public List<Interval> alternatives(@RequestParam Instant start, @RequestParam Instant end,
                                       @RequestParam(required = false) String ignoreId) {
        return calendar.alternatives(CurrentUser.id(), start, end, ignoreId);
    }

    @GetMapping("/free-slots")
    public List<FreeSlotDto> freeSlots(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                       @RequestParam(defaultValue = "30") int minMinutes,
                                       @RequestParam(defaultValue = "" + CalendarService.DEFAULT_BUFFER_MINUTES)
                                       int buffer) {
        return calendar.freeSlots(CurrentUser.id(), from, to, minMinutes, buffer);
    }

    @GetMapping("/preferences")
    public PreferencesDto preferences() {
        return calendar.preferences(CurrentUser.id());
    }

    @PutMapping("/preferences")
    public PreferencesDto savePreferences(@Valid @RequestBody PreferencesRequest req) {
        return calendar.savePreferences(CurrentUser.id(), req);
    }

    // ---------------------------------------------------------------- the user's own events

    @GetMapping("/custom/{id}")
    public EventDto get(@PathVariable UUID id) {
        return custom.get(CurrentUser.id(), id);
    }

    @PostMapping("/custom")
    @ResponseStatus(HttpStatus.CREATED)
    public EventDto create(@Valid @RequestBody EventRequest req) {
        return custom.create(CurrentUser.id(), req);
    }

    @PutMapping("/custom/{id}")
    public EventDto update(@PathVariable UUID id, @Valid @RequestBody EventRequest req) {
        return custom.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/custom/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate occurrence,
                       @RequestParam(defaultValue = "ALL") MoveScope scope) {
        custom.delete(CurrentUser.id(), id, occurrence, scope);
    }
}
