package com.dayora.study.academic.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ClassDto;
import com.dayora.study.academic.service.AcademicService.ModuleDetailDto;
import com.dayora.study.academic.service.AcademicService.ModuleDto;
import com.dayora.study.academic.service.AcademicService.ModuleRequest;
import com.dayora.study.academic.service.AcademicService.SemesterDto;
import com.dayora.study.academic.service.AcademicService.SemesterRequest;
import com.dayora.study.academic.service.AcademicService.SlotDto;
import com.dayora.study.academic.service.AcademicService.SlotRequest;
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

@Tag(name = "Academic structure")
@RestController
@RequestMapping("/api")
public class AcademicController {

    private final AcademicService academic;

    public AcademicController(AcademicService academic) {
        this.academic = academic;
    }

    // ---- semesters (E09-01) ----

    @GetMapping("/semesters")
    public List<SemesterDto> semesters() {
        return academic.listSemesters(CurrentUser.id());
    }

    @GetMapping("/semesters/active")
    public ResponseEntity<SemesterDto> active() {
        return academic.activeSemester(CurrentUser.id()).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/semesters")
    @ResponseStatus(HttpStatus.CREATED)
    public SemesterDto createSemester(@Valid @RequestBody SemesterRequest req) {
        return academic.createSemester(CurrentUser.id(), req);
    }

    @PutMapping("/semesters/{id}")
    public SemesterDto updateSemester(@PathVariable UUID id, @Valid @RequestBody SemesterRequest req) {
        return academic.updateSemester(CurrentUser.id(), id, req);
    }

    @PostMapping("/semesters/{id}/activate")
    public SemesterDto activate(@PathVariable UUID id) {
        return academic.activate(CurrentUser.id(), id);
    }

    @PostMapping("/semesters/{id}/archive")
    public SemesterDto archive(@PathVariable UUID id) {
        return academic.archive(CurrentUser.id(), id);
    }

    @DeleteMapping("/semesters/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSemester(@PathVariable UUID id) {
        academic.deleteSemester(CurrentUser.id(), id);
    }

    // ---- modules (E09-02, E09-04) ----

    @GetMapping("/modules")
    public List<ModuleDto> modules(@RequestParam(required = false) UUID semesterId) {
        return academic.listModules(CurrentUser.id(), semesterId);
    }

    @GetMapping("/modules/{id}")
    public ModuleDetailDto module(@PathVariable UUID id) {
        return academic.detail(CurrentUser.id(), id);
    }

    @PostMapping("/modules")
    @ResponseStatus(HttpStatus.CREATED)
    public ModuleDto createModule(@Valid @RequestBody ModuleRequest req) {
        return academic.createModule(CurrentUser.id(), req);
    }

    @PutMapping("/modules/{id}")
    public ModuleDto updateModule(@PathVariable UUID id, @Valid @RequestBody ModuleRequest req) {
        return academic.updateModule(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/modules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModule(@PathVariable UUID id) {
        academic.deleteModule(CurrentUser.id(), id);
    }

    // ---- timetable (E09-03) ----

    @PostMapping("/modules/{id}/slots")
    @ResponseStatus(HttpStatus.CREATED)
    public SlotDto addSlot(@PathVariable UUID id, @Valid @RequestBody SlotRequest req) {
        return academic.addSlot(CurrentUser.id(), id, req);
    }

    @PutMapping("/lecture-slots/{id}")
    public SlotDto updateSlot(@PathVariable UUID id, @Valid @RequestBody SlotRequest req) {
        return academic.updateSlot(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/lecture-slots/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSlot(@PathVariable UUID id) {
        academic.deleteSlot(CurrentUser.id(), id);
    }

    @GetMapping("/timetable")
    public List<ClassDto> timetable(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return academic.classes(CurrentUser.id(), from, to);
    }
}
