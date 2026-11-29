package com.dayora.common.storage;

import com.dayora.common.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Generic presigned upload / download endpoints (E00-10). Features store the returned key on their entity. */
@RestController
@RequestMapping("/api/files")
public class StorageController {

    private final StorageService storage;

    public StorageController(StorageService storage) {
        this.storage = storage;
    }

    public record PresignUploadRequest(@NotBlank String folder, @NotBlank String fileName,
                                       @NotBlank String contentType, @Positive long size) {
    }

    @PostMapping("/presign-upload")
    public StorageService.PresignedUpload presignUpload(@Valid @RequestBody PresignUploadRequest req) {
        return storage.presignUpload(CurrentUser.id(), req.folder(), req.fileName(), req.contentType(), req.size());
    }

    @GetMapping("/download-url")
    public Map<String, String> downloadUrl(@RequestParam String key) {
        return Map.of("url", storage.presignDownload(CurrentUser.id(), key));
    }

    @DeleteMapping
    public void delete(@RequestParam String key) {
        storage.delete(CurrentUser.id(), key);
    }
}
