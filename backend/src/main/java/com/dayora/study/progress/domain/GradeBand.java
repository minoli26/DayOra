package com.dayora.study.progress.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** One row of the user's grade scale, e.g. A- from 70 marks = 3.7 points (E14-02). */
@Getter
@Setter
@Entity
@Table(name = "grade_scale")
public class GradeBand extends UserOwnedEntity {

    @Column(nullable = false)
    private String letter;

    @Column(name = "min_mark", nullable = false)
    private BigDecimal minMark;

    @Column(nullable = false)
    private BigDecimal points;
}
