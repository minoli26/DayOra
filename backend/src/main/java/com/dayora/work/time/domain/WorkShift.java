package com.dayora.work.time.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/** A shift that repeats on some weekdays between two dates (E16-02). */
@Getter
@Setter
@Entity
@Table(name = "work_shifts")
public class WorkShift extends UserOwnedEntity {

    @Column(nullable = false)
    private String title;

    /** Bit 0 = Monday ... bit 6 = Sunday. */
    @Column(name = "days_mask", nullable = false)
    private short daysMask;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "from_date", nullable = false)
    private LocalDate fromDate;

    @Column(name = "to_date")
    private LocalDate toDate;

    private String location;

    @Column(nullable = false)
    private boolean fixed;

    @Column(nullable = false)
    private String color;
}
