package com.dayora.today.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A task the user pinned to the top priorities (E20-03). */
@Getter
@Setter
@Entity
@Table(name = "today_pins")
public class TodayPin extends UserOwnedEntity {

    /** Same id as the calendar item, e.g. {@code WORK_TASK:<uuid>}. */
    @Column(name = "item_id", nullable = false)
    private String itemId;
}
