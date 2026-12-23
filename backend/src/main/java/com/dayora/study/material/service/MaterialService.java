package com.dayora.study.material.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.storage.StorageService;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleRef;
import com.dayora.study.material.domain.LectureMaterial;
import com.dayora.study.material.repository.LectureMaterialRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lecture materials per module (E12-01): the browser uploads the file straight to S3 with a presigned URL, then
 * registers it here. Every new or replaced file publishes a {@link MaterialStoredEvent}, so text extraction and
 * indexing (E12-02, E12-03) run in the background after the upload.
 */
@Service
public class MaterialService {

    static final String FOLDER = "materials";

    private final LectureMaterialRepository materials;
    private final StorageService storage;
    private final AcademicService academic;
    private final ApplicationEventPublisher events;

    public MaterialService(LectureMaterialRepository materials, StorageService storage, AcademicService academic,
                           ApplicationEventPublisher events) {
        this.materials = materials;
        this.storage = storage;
        this.academic = academic;
        this.events = events;
    }

    /** Published after a file is added or replaced; listeners run after the transaction commits (E12-02). */
    public record MaterialStoredEvent(UUID userId, UUID materialId) {
    }

    /** What text extraction needs to know about a file (E12-02). */
    public record MaterialSource(UUID id, UUID moduleId, String title, LectureMaterial.Kind kind, String fileKey,
                                 String fileName, String contentType, long sizeBytes, String notes) {
    }

    public record ReplaceRequest(@NotBlank @Size(max = 500) String key, @NotBlank @Size(max = 255) String fileName,
                                 @NotBlank String contentType, @Positive long size) {
    }

    public record UploadRequest(@NotBlank @Size(max = 255) String fileName, @NotBlank String contentType,
                                @Positive long size) {
    }

    public record CreateRequest(@NotBlank @Size(max = 500) String key, @Size(max = 150) String title,
                                @NotBlank @Size(max = 255) String fileName, @NotBlank String contentType,
                                @Positive long size, @Min(1) @Max(52) Integer weekNo, @Size(max = 2000) String notes) {
    }

    public record UpdateRequest(@NotBlank @Size(max = 150) String title, @Min(1) @Max(52) Integer weekNo,
                                @Size(max = 2000) String notes) {
    }

    public record ModuleTag(UUID id, String code, String name, String color) {
    }

    public record MaterialDto(UUID id, ModuleTag module, String title, LectureMaterial.Kind kind, String fileName,
                              String contentType, long sizeBytes, Integer weekNo, String notes, boolean previewable,
                              Instant uploadedAt) {
    }

    public record LinkDto(String url) {
    }

    @Transactional(readOnly = true)
    public StorageService.PresignedUpload uploadUrl(UUID userId, UUID moduleId, UploadRequest req) {
        academic.requireModule(userId, moduleId);
        requireType(req.contentType());
        return storage.presignUpload(userId, FOLDER, req.fileName(), req.contentType().toLowerCase(), req.size(),
                MaterialTypes.ALLOWED.keySet(), MaterialTypes.MAX_BYTES);
    }

    @Transactional
    public MaterialDto create(UUID userId, UUID moduleId, CreateRequest req) {
        return create(userId, moduleId, req, true);
    }

    /** {@code indexInBackground} false: the caller indexes the file itself (demo seed, which then exits). */
    @Transactional
    public MaterialDto create(UUID userId, UUID moduleId, CreateRequest req, boolean indexInBackground) {
        ModuleRef m = academic.requireModule(userId, moduleId);
        LectureMaterial.Kind kind = requireType(req.contentType());
        if (req.size() > MaterialTypes.MAX_BYTES) {
            throw new BadRequestException("FILE_TOO_LARGE", "Lecture materials can be at most 25 MB");
        }
        storage.requireOwned(userId, req.key());
        if (!req.key().contains("/" + FOLDER + "/")) {
            throw new BadRequestException("INVALID_KEY", "Upload the file with the materials upload URL first");
        }
        if (materials.existsByFileKey(req.key())) {
            throw new ConflictException("ALREADY_ADDED", "This file is already in your materials");
        }
        LectureMaterial lm = new LectureMaterial();
        lm.setUserId(userId);
        lm.setModuleId(m.id());
        lm.setKind(kind);
        lm.setFileKey(req.key());
        lm.setFileName(req.fileName().trim());
        lm.setContentType(req.contentType().toLowerCase());
        lm.setSizeBytes(req.size());
        lm.setTitle(req.title() == null || req.title().isBlank() ? stripExtension(req.fileName()) : req.title().trim());
        lm.setWeekNo(req.weekNo() == null ? null : req.weekNo().shortValue());
        lm.setNotes(blankToNull(req.notes()));
        materials.save(lm);
        if (indexInBackground) {
            events.publishEvent(new MaterialStoredEvent(userId, lm.getId()));
        }
        return toDto(lm, m);
    }

    /** E12-03 replace the file of a material; its old text chunks are rebuilt from the new file. */
    @Transactional
    public MaterialDto replaceFile(UUID userId, UUID id, ReplaceRequest req) {
        LectureMaterial lm = get(userId, id);
        LectureMaterial.Kind kind = requireType(req.contentType());
        if (req.size() > MaterialTypes.MAX_BYTES) {
            throw new BadRequestException("FILE_TOO_LARGE", "Lecture materials can be at most 25 MB");
        }
        storage.requireOwned(userId, req.key());
        if (!req.key().contains("/" + FOLDER + "/")) {
            throw new BadRequestException("INVALID_KEY", "Upload the file with the materials upload URL first");
        }
        if (materials.existsByFileKey(req.key())) {
            throw new ConflictException("ALREADY_ADDED", "This file is already in your materials");
        }
        String oldKey = lm.getFileKey();
        lm.setKind(kind);
        lm.setFileKey(req.key());
        lm.setFileName(req.fileName().trim());
        lm.setContentType(req.contentType().toLowerCase());
        lm.setSizeBytes(req.size());
        materials.save(lm);
        storage.delete(userId, oldKey);
        events.publishEvent(new MaterialStoredEvent(userId, lm.getId()));
        return toDto(lm, academic.moduleRefs(userId).get(lm.getModuleId()));
    }

    @Transactional(readOnly = true)
    public MaterialSource source(UUID userId, UUID id) {
        LectureMaterial lm = get(userId, id);
        return new MaterialSource(lm.getId(), lm.getModuleId(), lm.getTitle(), lm.getKind(), lm.getFileKey(),
                lm.getFileName(), lm.getContentType(), lm.getSizeBytes(), lm.getNotes());
    }

    /** Ids of every material the user has, optionally for one module. */
    @Transactional(readOnly = true)
    public List<UUID> ids(UUID userId, UUID moduleId) {
        List<LectureMaterial> list = moduleId == null ? materials.findByUserIdOrderByCreatedAtDesc(userId)
                : materials.findByUserIdAndModuleIdOrderByWeekNoAscCreatedAtDesc(userId, moduleId);
        return list.stream().map(LectureMaterial::getId).toList();
    }

    @Transactional(readOnly = true)
    public List<MaterialDto> list(UUID userId, UUID moduleId) {
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        List<LectureMaterial> list = moduleId == null ? materials.findByUserIdOrderByCreatedAtDesc(userId)
                : materials.findByUserIdAndModuleIdOrderByWeekNoAscCreatedAtDesc(userId, moduleId);
        return list.stream().map(lm -> toDto(lm, mods.get(lm.getModuleId()))).toList();
    }

    @Transactional
    public MaterialDto update(UUID userId, UUID id, UpdateRequest req) {
        LectureMaterial lm = get(userId, id);
        lm.setTitle(req.title().trim());
        lm.setWeekNo(req.weekNo() == null ? null : req.weekNo().shortValue());
        lm.setNotes(blankToNull(req.notes()));
        return toDto(lm, academic.moduleRefs(userId).get(lm.getModuleId()));
    }

    /** Short-lived link to open (preview) or download the file. */
    @Transactional(readOnly = true)
    public LinkDto link(UUID userId, UUID id) {
        return new LinkDto(storage.presignDownload(userId, get(userId, id).getFileKey()));
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        LectureMaterial lm = get(userId, id);
        materials.delete(lm);
        storage.delete(userId, lm.getFileKey());
    }

    private static LectureMaterial.Kind requireType(String contentType) {
        return MaterialTypes.kindOf(contentType).orElseThrow(() -> new BadRequestException("FILE_TYPE_NOT_ALLOWED",
                "Upload a PDF, PowerPoint, Word document or image"));
    }

    static String stripExtension(String fileName) {
        String name = fileName.trim();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private LectureMaterial get(UUID userId, UUID id) {
        return materials.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Material"));
    }

    private static MaterialDto toDto(LectureMaterial lm, ModuleRef m) {
        return new MaterialDto(lm.getId(), m == null ? null : new ModuleTag(m.id(), m.code(), m.name(), m.color()),
                lm.getTitle(), lm.getKind(), lm.getFileName(), lm.getContentType(), lm.getSizeBytes(),
                lm.getWeekNo() == null ? null : lm.getWeekNo().intValue(), lm.getNotes(),
                MaterialTypes.previewable(lm.getKind()), lm.getCreatedAt());
    }
}
