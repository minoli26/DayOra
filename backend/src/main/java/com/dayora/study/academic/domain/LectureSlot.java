package com.dayora.study.academic.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalTime;
import java.util.UUID;

/** A weekly class (lecture, lab or tutorial). Fixed slots are never moved by the planner (E09-03). */
@Getter
@Setter
@Entity
@Table(name = "lecture_slots")
public class LectureSlot extends UserOwnedEntity {

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    /** ISO day of week, 1 = Monday ... 7 = Sunday. */
    @Column(name = "day_of_week", nullable = false)
    private short dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type = Type.LECTURE;

    private String venue;

    private String link;

    @Column(nullable = false)
    private boolean fixed = true;

    public enum Type { LECTURE, LAB, TUTORIAL }
}
