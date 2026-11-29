package com.gradeflow.server.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Public endpoints used by the host's health check and by the web app to wake a sleeping server. */
@RestController
public class HealthController {

    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/")
    public Map<String, String> root() {
        return Map.of("service", "GradeFlow API", "status", "ok", "health", "/api/health");
    }
}
