package com.dayora.study.material.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** A lecture file (PDF, slides, document or image) stored per module (E12-01). */
@Getter
@Setter
@Entity
@Table(name = "lecture_materials")
public class LectureMaterial extends UserOwnedEntity {

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Kind kind;

    @Column(name = "file_key", nullable = false, updatable = false)
    private String fileKey;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "week_no")
    private Short weekNo;

    private String notes;

    public enum Kind { PDF, SLIDES, DOCUMENT, IMAGE }
}
