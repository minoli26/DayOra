package com.dayora.finance.savings.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.common.storage.StorageService;
import com.dayora.finance.savings.service.SavingsService;
import com.dayora.finance.savings.service.SavingsService.ContributionDto;
import com.dayora.finance.savings.service.SavingsService.ContributionRequest;
import com.dayora.finance.savings.service.SavingsService.GoalDto;
import com.dayora.finance.savings.service.SavingsService.GoalRequest;
import com.dayora.finance.savings.service.SavingsService.ImageAttachRequest;
import com.dayora.finance.savings.service.SavingsService.ImageUploadRequest;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Savings goals")
@RestController
@RequestMapping("/api/goals")
public class SavingsController {

    private final SavingsService savings;

    public SavingsController(SavingsService savings) {
        this.savings = savings;
    }

    @GetMapping
    public List<GoalDto> list() {
        return savings.list(CurrentUser.id());
    }

    @GetMapping("/{id}")
    public GoalDto get(@PathVariable UUID id) {
        return savings.find(CurrentUser.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GoalDto create(@Valid @RequestBody GoalRequest req) {
        return savings.create(CurrentUser.id(), req);
    }

    @PutMapping("/{id}")
    public GoalDto update(@PathVariable UUID id, @Valid @RequestBody GoalRequest req) {
        return savings.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        savings.delete(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/contributions")
    @ResponseStatus(HttpStatus.CREATED)
    public GoalDto contribute(@PathVariable UUID id, @Valid @RequestBody ContributionRequest req) {
        return savings.contribute(CurrentUser.id(), id, req);
    }

    @GetMapping("/{id}/contributions")
    public List<ContributionDto> history(@PathVariable UUID id) {
        return savings.history(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/image/upload-url")
    public StorageService.PresignedUpload imageUploadUrl(@PathVariable UUID id,
                                                         @Valid @RequestBody ImageUploadRequest req) {
        return savings.imageUploadUrl(CurrentUser.id(), id, req);
    }

    @PutMapping("/{id}/image")
    public GoalDto attachImage(@PathVariable UUID id, @Valid @RequestBody ImageAttachRequest req) {
        return savings.attachImage(CurrentUser.id(), id, req.key());
    }
}
