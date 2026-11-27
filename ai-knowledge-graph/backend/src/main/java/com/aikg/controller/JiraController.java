package com.aikg.controller;

import com.aikg.model.dto.GapDto;
import com.aikg.service.jira.JiraMatchService;
import com.aikg.service.jira.JiraSyncService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/jira")
public class JiraController {

    private final JiraSyncService syncService;
    private final JiraMatchService matchService;

    public JiraController(JiraSyncService syncService, JiraMatchService matchService) {
        this.syncService = syncService;
        this.matchService = matchService;
    }

    @PostMapping("/sync")
    public ResponseEntity<Map<String, String>> sync(@RequestParam String projectId) {
        syncService.syncAllIssues(projectId);
        return ResponseEntity.ok(Map.of("status", "Sync started", "projectId", projectId));
    }

    @GetMapping("/gaps")
    public List<GapDto> getGaps(@RequestParam String projectId) {
        return matchService.detectGaps(
                syncService.fetchLatestIssuesAndMatch(projectId)
        );
    }

    @PostMapping("/webhook")
    public ResponseEntity<Map<String, String>> webhook(@RequestBody Map<String, Object> payload, @RequestParam String projectId) {
        syncService.processWebhookEvent(payload, projectId);
        return ResponseEntity.ok(Map.of("status", "Webhook processed", "projectId", projectId));
    }
}

