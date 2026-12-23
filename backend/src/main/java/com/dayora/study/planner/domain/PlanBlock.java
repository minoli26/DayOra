package com.dayora.study.planner.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.study.planner.engine.StudyItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One block of the study plan (E24-04): proposed, accepted (with its study session) or missed. */
@Getter
@Setter
@Entity
@Table(name = "study_plan_blocks")
public class PlanBlock extends UserOwnedEntity {

    public enum Status { PROPOSED, ACCEPTED, MISSED }

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false)
    private StudyItem.Kind itemType;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(nullable = false)
    private String title;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PROPOSED;

    @Column(nullable = false)
    private boolean locked;

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(nullable = false)
    private BigDecimal priority;

    @Column(nullable = false)
    private BigDecimal penalty = BigDecimal.ZERO;

    private String reason;

    public int minutes() {
        return (int) java.time.Duration.between(startAt, endAt).toMinutes();
    }
}
