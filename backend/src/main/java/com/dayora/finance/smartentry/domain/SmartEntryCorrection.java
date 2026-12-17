package com.dayora.finance.smartentry.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** E08-04: the user changed the suggested category before saving. Used to retrain the classifier. */
@Getter
@Setter
@Entity
@Table(name = "smart_entry_corrections")
public class SmartEntryCorrection extends UserOwnedEntity {

    public enum Source { TEXT, VOICE, RECEIPT }

    @Column(name = "input_text", nullable = false)
    private String inputText;

    @Column(name = "predicted_category_id")
    private UUID predictedCategoryId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source;
}
