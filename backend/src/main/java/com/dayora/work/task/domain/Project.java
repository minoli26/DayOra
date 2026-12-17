package com.dayora.work.task.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/** A group of work tasks with an optional deadline (E15-02). */
@Getter
@Setter
@Entity
@Table(name = "projects")
public class Project extends UserOwnedEntity {

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false)
    private String color;

    private LocalDate deadline;

    @Column(nullable = false)
    private boolean archived;
}
