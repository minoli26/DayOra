package com.dayora.study.academic.service;

import java.util.List;
import java.util.UUID;

/**
 * Lets other study epics add facts to the module detail page (next deadline, hours studied, current average...)
 * without the academic module knowing about them (E09-04).
 */
public interface ModuleSummaryContributor {

    List<Item> summarize(UUID userId, UUID moduleId);

    /** One fact; lower order is shown first. Tone is neutral, success, warning or danger. */
    record Item(String key, String label, String value, String tone, int order) {
    }
}
