package com.dayora.common.domain;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/**
 * Every user-owned row carries {@code user_id}. Repositories must always filter by it so that a user can
 * only ever read their own data (E01-08, NFR Privacy).
 */
@Getter
@Setter
@MappedSuperclass
public abstract class UserOwnedEntity extends BaseEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;
}
