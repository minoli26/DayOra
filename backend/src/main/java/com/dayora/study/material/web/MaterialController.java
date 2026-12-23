package com.dayora.study.material.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.common.storage.StorageService;
import com.dayora.study.material.service.MaterialService;
import com.dayora.study.material.service.MaterialService.CreateRequest;
import com.dayora.study.material.service.MaterialService.LinkDto;
import com.dayora.study.material.service.MaterialService.MaterialDto;
import com.dayora.study.material.service.MaterialService.ReplaceRequest;
import com.dayora.study.material.service.MaterialService.UpdateRequest;
import com.dayora.study.material.service.MaterialService.UploadRequest;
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

@Tag(name = "Lecture materials")
@RestController
@RequestMapping("/api")
public class MaterialController {

    private final MaterialService materials;

    public MaterialController(MaterialService materials) {
        this.materials = materials;
    }

    @PostMapping("/modules/{moduleId}/materials/upload-url")
    public StorageService.PresignedUpload uploadUrl(@PathVariable UUID moduleId, @Valid @RequestBody UploadRequest req) {
        return materials.uploadUrl(CurrentUser.id(), moduleId, req);
    }

    @PostMapping("/modules/{moduleId}/materials")
    @ResponseStatus(HttpStatus.CREATED)
    public MaterialDto create(@PathVariable UUID moduleId, @Valid @RequestBody CreateRequest req) {
        return materials.create(CurrentUser.id(), moduleId, req);
    }

    @GetMapping("/materials")
    public List<MaterialDto> list(@RequestParam(required = false) UUID moduleId) {
        return materials.list(CurrentUser.id(), moduleId);
    }

    @PutMapping("/materials/{id}")
    public MaterialDto update(@PathVariable UUID id, @Valid @RequestBody UpdateRequest req) {
        return materials.update(CurrentUser.id(), id, req);
    }

    /** E12-03 swap the file (upload it with the upload URL first); the material is re-indexed. */
    @PutMapping("/materials/{id}/file")
    public MaterialDto replaceFile(@PathVariable UUID id, @Valid @RequestBody ReplaceRequest req) {
        return materials.replaceFile(CurrentUser.id(), id, req);
    }

    @GetMapping("/materials/{id}/link")
    public LinkDto link(@PathVariable UUID id) {
        return materials.link(CurrentUser.id(), id);
    }

    @DeleteMapping("/materials/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        materials.delete(CurrentUser.id(), id);
    }
}
