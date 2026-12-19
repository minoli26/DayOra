package com.dayora.common.event;

import java.util.UUID;

/**
 * A row the user owns was created, changed or deleted. Published by {@link EntityChangePublisher} for entities that
 * list it as their entity listener, so the insight engine (E21-03) reacts without the modules knowing about it.
 *
 * @param entity simple class name of the entity, e.g. {@code WorkTask}
 */
public record EntityChangedEvent(UUID userId, String entity) {
}
