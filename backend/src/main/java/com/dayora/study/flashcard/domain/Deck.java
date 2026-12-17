package com.dayora.study.flashcard.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** A flashcard deck for a module or a free topic (E13-01). */
@Getter
@Setter
@Entity
@Table(name = "flashcard_decks")
public class Deck extends UserOwnedEntity {

    @Column(name = "module_id")
    private UUID moduleId;

    @Column(nullable = false)
    private String name;

    private String description;
}
