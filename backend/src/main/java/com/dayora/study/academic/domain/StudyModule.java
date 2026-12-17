package com.dayora.study.academic.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/** A course module in a semester, e.g. SE2020 Software Architecture, 3 credits (E09-02). */
@Getter
@Setter
@Entity
@Table(name = "study_modules")
public class StudyModule extends UserOwnedEntity {

    @Column(name = "semester_id", nullable = false)
    private UUID semesterId;

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private BigDecimal credits;

    private String lecturer;

    @Column(nullable = false)
    private String color = "#6366f1";
}
