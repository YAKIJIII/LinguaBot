package ru.linguabot.controller;

import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {
    private final JdbcTemplate db;
    public HealthController(JdbcTemplate db) { this.db = db; }
    @GetMapping
    public ResponseEntity<Map<String,String>> health() {
        try {
            Boolean ready = db.queryForObject("SELECT to_regclass('users') IS NOT NULL AND to_regclass('access_tokens') IS NOT NULL AND to_regclass('progress') IS NOT NULL", Boolean.class);
            if (Boolean.TRUE.equals(ready)) return ResponseEntity.ok(Map.of("status", "UP", "database", "UP"));
        } catch (DataAccessException e) { /* Do not expose connection details. */ }
        return ResponseEntity.status(503).body(Map.of("status", "DOWN", "database", "UNAVAILABLE"));
    }
}
