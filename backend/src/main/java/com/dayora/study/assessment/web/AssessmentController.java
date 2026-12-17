package com.dayora.study.assessment.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.study.assessment.domain.Assignment;
import com.dayora.study.assessment.service.AssessmentService;
import com.dayora.study.assessment.service.AssessmentService.AssignmentDto;
import com.dayora.study.assessment.service.AssessmentService.AssignmentRequest;
import com.dayora.study.assessment.service.AssessmentService.DeadlineDto;
import com.dayora.study.assessment.service.AssessmentService.ExamDto;
import com.dayora.study.assessment.service.AssessmentService.ExamRequest;
import com.dayora.study.assessment.service.AssessmentService.ExamResultRequest;
import com.dayora.study.assessment.service.AssessmentService.GradeRequest;
import com.dayora.study.assessment.service.AssessmentService.StatusChangeDto;
import com.dayora.study.assessment.service.AssessmentService.StatusRequest;
import com.dayora.study.assessment.service.AssessmentService.SubtaskRequest;
import com.dayora.study.assessment.service.AssessmentService.TopicRequest;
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

@Tag(name = "Assignments and exams")
@RestController
@RequestMapping("/api")
public class AssessmentController {

    private final AssessmentService service;

    public AssessmentController(AssessmentService service) {
        this.service = service;
    }

    @GetMapping("/assignments")
    public List<AssignmentDto> assignments(@RequestParam(required = false) UUID moduleId,
                                           @RequestParam(required = false) Assignment.Status status) {
        return service.listAssignments(CurrentUser.id(), moduleId, status);
    }

    @GetMapping("/assignments/{id}")
    public AssignmentDto assignment(@PathVariable UUID id) {
        return service.getAssignment(CurrentUser.id(), id);
    }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentDto create(@Valid @RequestBody AssignmentRequest req) {
        return service.createAssignment(CurrentUser.id(), req);
    }

    @PutMapping("/assignments/{id}")
    public AssignmentDto update(@PathVariable UUID id, @Valid @RequestBody AssignmentRequest req) {
        return service.updateAssignment(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/assignments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.deleteAssignment(CurrentUser.id(), id);
    }

    @PostMapping("/assignments/{id}/status")
    public AssignmentDto status(@PathVariable UUID id, @Valid @RequestBody StatusRequest req) {
        return service.changeStatus(CurrentUser.id(), id, req.status());
    }

    @PostMapping("/assignments/{id}/grade")
    public AssignmentDto grade(@PathVariable UUID id, @Valid @RequestBody GradeRequest req) {
        return service.grade(CurrentUser.id(), id, req);
    }

    @GetMapping("/assignments/{id}/history")
    public List<StatusChangeDto> history(@PathVariable UUID id) {
        return service.history(CurrentUser.id(), id);
    }

    @PostMapping("/assignments/{id}/subtasks")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentDto addSubtask(@PathVariable UUID id, @Valid @RequestBody SubtaskRequest req) {
        return service.addSubtask(CurrentUser.id(), id, req);
    }

    @PutMapping("/assignment-subtasks/{id}")
    public AssignmentDto updateSubtask(@PathVariable UUID id, @Valid @RequestBody SubtaskRequest req) {
        return service.updateSubtask(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/assignment-subtasks/{id}")
    public AssignmentDto deleteSubtask(@PathVariable UUID id) {
        return service.deleteSubtask(CurrentUser.id(), id);
    }

    @GetMapping("/exams")
    public List<ExamDto> exams(@RequestParam(required = false) UUID moduleId) {
        return service.listExams(CurrentUser.id(), moduleId);
    }

    @PostMapping("/exams")
    @ResponseStatus(HttpStatus.CREATED)
    public ExamDto createExam(@Valid @RequestBody ExamRequest req) {
        return service.createExam(CurrentUser.id(), req);
    }

    @PutMapping("/exams/{id}")
    public ExamDto updateExam(@PathVariable UUID id, @Valid @RequestBody ExamRequest req) {
        return service.updateExam(CurrentUser.id(), id, req);
    }

    @PostMapping("/exams/{id}/result")
    public ExamDto result(@PathVariable UUID id, @Valid @RequestBody ExamResultRequest req) {
        return service.recordResult(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/exams/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExam(@PathVariable UUID id) {
        service.deleteExam(CurrentUser.id(), id);
    }

    @PostMapping("/exams/{id}/topics")
    @ResponseStatus(HttpStatus.CREATED)
    public ExamDto addTopic(@PathVariable UUID id, @Valid @RequestBody TopicRequest req) {
        return service.addTopic(CurrentUser.id(), id, req);
    }

    @PutMapping("/exam-topics/{id}")
    public ExamDto updateTopic(@PathVariable UUID id, @Valid @RequestBody TopicRequest req) {
        return service.updateTopic(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/exam-topics/{id}")
    public ExamDto deleteTopic(@PathVariable UUID id) {
        return service.deleteTopic(CurrentUser.id(), id);
    }

    @GetMapping("/deadlines")
    public List<DeadlineDto> deadlines(@RequestParam(defaultValue = "14") int days) {
        return service.deadlines(CurrentUser.id(), days);
    }
}
