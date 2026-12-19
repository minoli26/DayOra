package com.dayora.work.task.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.common.event.EntityChangePublisher;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** A work task or, when parentId is set, one of its subtasks (E15-01, E15-04). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "work_tasks")
public class WorkTask extends UserOwnedEntity {

    public enum Priority { LOW, MEDIUM, HIGH, URGENT }

    public enum Status { TODO, IN_PROGRESS, REVIEW, DONE }

    @Column(name = "project_id")
    private UUID projectId;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(nullable = false)
    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority = Priority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.TODO;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "estimate_minutes")
    private Integer estimateMinutes;

    @Column(nullable = false)
    private boolean important;

    /** Null means "work it out from the due date" (E15-05). */
    private Boolean urgent;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "completed_at")
    private Instant completedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "work_task_tags", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "tag")
    private Set<String> tags = new LinkedHashSet<>();
}
