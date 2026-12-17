package com.dayora.study.progress.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.study.progress.service.ProgressService;
import com.dayora.study.progress.service.ProgressService.BandDto;
import com.dayora.study.progress.service.ProgressService.GpaSummary;
import com.dayora.study.progress.service.ProgressService.ModuleProgress;
import com.dayora.study.progress.service.ProgressService.PredictRequest;
import com.dayora.study.progress.service.ProgressService.Prediction;
import com.dayora.study.progress.service.ProgressService.ResultRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Academic progress and GPA")
@RestController
@Validated
@RequestMapping("/api")
public class ProgressController {

    private final ProgressService progress;

    public ProgressController(ProgressService progress) {
        this.progress = progress;
    }

    @GetMapping("/progress/modules")
    public List<ModuleProgress> modules() {
        return progress.modules(CurrentUser.id());
    }

    @GetMapping("/grade-scale")
    public List<BandDto> scale() {
        return progress.scale(CurrentUser.id());
    }

    @PutMapping("/grade-scale")
    public List<BandDto> replaceScale(@RequestBody List<@Valid BandDto> req) {
        return progress.replaceScale(CurrentUser.id(), req);
    }

    @PostMapping("/grade-scale/reset")
    public List<BandDto> resetScale() {
        return progress.resetScale(CurrentUser.id());
    }

    @PutMapping("/modules/{id}/result")
    public ModuleProgress setResult(@PathVariable UUID id, @Valid @RequestBody ResultRequest req) {
        return progress.setResult(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/modules/{id}/result")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearResult(@PathVariable UUID id) {
        progress.clearResult(CurrentUser.id(), id);
    }

    @GetMapping("/gpa")
    public GpaSummary gpa() {
        return progress.gpa(CurrentUser.id());
    }

    @PostMapping("/gpa/predict")
    public Prediction predict(@Valid @RequestBody PredictRequest req) {
        return progress.predict(CurrentUser.id(), req);
    }
}
