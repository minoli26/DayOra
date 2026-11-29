package com.dayora.common.web;

import com.dayora.common.time.AppClock;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Lightweight public health endpoint (E00-02). Detailed health lives at /actuator/health. */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final AppClock clock;

    public HealthController(AppClock clock) {
        this.clock = clock;
    }

    @GetMapping
    public Map<String, Object> health() {
        return Map.of("status", "UP", "service", "dayora-backend", "time", clock.now().toString());
    }
}
