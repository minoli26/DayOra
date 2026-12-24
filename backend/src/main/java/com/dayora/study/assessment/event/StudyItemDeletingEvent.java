package com.dayora.study.assessment.event;

import java.util.UUID;

/**
 * Published just before an assignment or exam is deleted, inside the same database transaction, so that modules that
 * planned something for it can remove their part.
 */
public record StudyItemDeletingEvent(UUID userId, UUID itemId) {
}
