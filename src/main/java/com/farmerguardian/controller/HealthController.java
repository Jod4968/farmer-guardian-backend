package com.farmerguardian.controller;

import java.time.Instant;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cheap liveness probe. The dashboard polls this to show an "backend online" badge,
 * and it is the fastest way to confirm CORS is wired correctly.
 */
@RestController
public class HealthController {

    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of(
                "status", "UP",
                "service", "proactive-farmer-guardian",
                "timestamp", Instant.now().toString());
    }
}
