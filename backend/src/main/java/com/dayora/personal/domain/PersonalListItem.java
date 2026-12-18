package com.dayora.personal.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** One line of a custom personal list, ticked off when done. */
@Getter
@Setter
@Entity
@Table(name = "personal_list_items")
public class PersonalListItem extends UserOwnedEntity {

    @Column(name = "list_id", nullable = false, updatable = false)
    private UUID listId;

    @Column(nullable = false)
    private String text;

    private String note;

    @Column(nullable = false)
    private boolean done;
}
