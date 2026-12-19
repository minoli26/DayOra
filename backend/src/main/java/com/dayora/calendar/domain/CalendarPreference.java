package com.dayora.calendar.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Calendar filters and view, remembered per user (E18-03). Lists are stored comma separated. */
@Getter
@Setter
@Entity
@Table(name = "calendar_preferences")
public class CalendarPreference extends UserOwnedEntity {

    @Column(name = "hidden_types", nullable = false)
    private String hiddenTypes = "";

    @Column(name = "hidden_modules", nullable = false)
    private String hiddenModules = "";

    @Column(name = "default_view", nullable = false)
    private String defaultView = "timeGridWeek";
}
