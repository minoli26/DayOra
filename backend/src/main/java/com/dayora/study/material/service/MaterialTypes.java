package com.dayora.study.material.service;

import com.dayora.study.material.domain.LectureMaterial;

import java.util.Map;
import java.util.Optional;

/** Which files can be uploaded as lecture materials and how they are grouped (E12-01). */
public final class MaterialTypes {

    public static final long MAX_BYTES = 25L * 1024 * 1024;

    public static final Map<String, LectureMaterial.Kind> ALLOWED = Map.of(
            "application/pdf", LectureMaterial.Kind.PDF,
            "application/vnd.openxmlformats-officedocument.presentationml.presentation", LectureMaterial.Kind.SLIDES,
            "application/vnd.ms-powerpoint", LectureMaterial.Kind.SLIDES,
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", LectureMaterial.Kind.DOCUMENT,
            "application/msword", LectureMaterial.Kind.DOCUMENT,
            "image/jpeg", LectureMaterial.Kind.IMAGE,
            "image/png", LectureMaterial.Kind.IMAGE,
            "image/webp", LectureMaterial.Kind.IMAGE);

    private MaterialTypes() {
    }

    public static Optional<LectureMaterial.Kind> kindOf(String contentType) {
        return Optional.ofNullable(contentType == null ? null : ALLOWED.get(contentType.toLowerCase()));
    }

    /** PDFs and images can be shown in the browser; slides and documents are downloaded. */
    public static boolean previewable(LectureMaterial.Kind kind) {
        return kind == LectureMaterial.Kind.PDF || kind == LectureMaterial.Kind.IMAGE;
    }
}
