package com.dayora.study.session.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.study.session.service.StudyService;
import com.dayora.study.session.service.StudyService.LogDto;
import com.dayora.study.session.service.StudyService.LogRequest;
import com.dayora.study.session.service.StudyService.SessionDto;
import com.dayora.study.session.service.StudyService.SessionRequest;
import com.dayora.study.session.service.StudyService.StatsDto;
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
import java.util.UUID;

@Tag(name = "Study sessions")
@RestController
@RequestMapping("/api")
public class StudyController {

    private final StudyService study;

    public StudyController(StudyService study) {
        this.study = study;
    }

    @GetMapping("/study-sessions")
    public List<SessionDto> sessions(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return study.sessions(CurrentUser.id(), from, to);
    }

    @PostMapping("/study-sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionDto plan(@Valid @RequestBody SessionRequest req) {
        return study.plan(CurrentUser.id(), req);
    }

    @PutMapping("/study-sessions/{id}")
    public SessionDto update(@PathVariable UUID id, @Valid @RequestBody SessionRequest req) {
        return study.update(CurrentUser.id(), id, req);
    }

    @PostMapping("/study-sessions/{id}/skip")
    public SessionDto skip(@PathVariable UUID id) {
        return study.skip(CurrentUser.id(), id);
    }

    @DeleteMapping("/study-sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSession(@PathVariable UUID id) {
        study.deleteSession(CurrentUser.id(), id);
    }

    @GetMapping("/study-logs")
    public List<LogDto> logs(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                             @RequestParam(required = false) UUID moduleId) {
        LocalDate end = to == null ? LocalDate.now().plusDays(1) : to;
        LocalDate start = from == null ? end.minusDays(30) : from;
        return study.logs(CurrentUser.id(), start, end, moduleId);
    }

    @PostMapping("/study-logs")
    @ResponseStatus(HttpStatus.CREATED)
    public LogDto log(@Valid @RequestBody LogRequest req) {
        return study.log(CurrentUser.id(), req);
    }

    @PutMapping("/study-logs/{id}")
    public LogDto updateLog(@PathVariable UUID id, @Valid @RequestBody LogRequest req) {
        return study.updateLog(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/study-logs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLog(@PathVariable UUID id) {
        study.deleteLog(CurrentUser.id(), id);
    }

    @GetMapping("/study-stats")
    public StatsDto stats(@RequestParam(defaultValue = "8") int weeks) {
        return study.stats(CurrentUser.id(), weeks);
    }
}
