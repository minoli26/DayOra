package com.dayora.common.event;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** JPA entity listener that turns changes into {@link EntityChangedEvent}s. */
@Component
public class EntityChangePublisher {

    private final ApplicationEventPublisher events;

    public EntityChangePublisher(ApplicationEventPublisher events) {
        this.events = events;
    }

    @PostPersist
    @PostUpdate
    @PostRemove
    void changed(UserOwnedEntity e) {
        events.publishEvent(new EntityChangedEvent(e.getUserId(), e.getClass().getSimpleName()));
    }
}
