package com.dayora.study.progress.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/** The final grade of a module, used for semester and cumulative GPA (E14-02). */
@Getter
@Setter
@Entity
@Table(name = "module_results")
public class ModuleResult extends UserOwnedEntity {

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(nullable = false)
    private String letter;

    @Column(nullable = false)
    private BigDecimal points;

    private BigDecimal mark;
}
