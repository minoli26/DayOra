package com.dayora.personal.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A list the user made themselves in the Personal area, e.g. "Books to read". Shown in the sidebar. */
@Getter
@Setter
@Entity
@Table(name = "personal_lists")
public class PersonalList extends UserOwnedEntity {

    @Column(nullable = false)
    private String name;

    /** Icon key picked in the app (e.g. "book", "gift"). */
    @Column(nullable = false)
    private String icon = "list";
}
