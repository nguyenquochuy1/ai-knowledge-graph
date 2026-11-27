package com.aikg.controller;

import com.aikg.model.entity.ProjectEntity;
import com.aikg.service.ProjectService;
import com.aikg.service.graph.GraphService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for project management.
 */
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final GraphService graphService;

    public ProjectController(ProjectService projectService, GraphService graphService) {
        this.projectService = projectService;
        this.graphService = graphService;
    }

    @GetMapping
    public ResponseEntity<List<ProjectEntity>> listProjects() {
        return ResponseEntity.ok(projectService.getAllProjects());
    }

    @PostMapping
    public ResponseEntity<?> createProject(@RequestBody Map<String, String> body) {
        try {
            String name = body.getOrDefault("name", "New Project");
            String description = body.getOrDefault("description", "");
            String jiraHost = body.getOrDefault("jiraHost", "");
            String jiraToken = body.getOrDefault("jiraToken", "");
            String gitRepoUrl = body.getOrDefault("gitRepoUrl", "");
            ProjectEntity project = projectService.createProject(name, description, jiraHost, jiraToken, gitRepoUrl);
            return ResponseEntity.ok(project);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("error", e.getClass().getName(), "message", e.getMessage() != null ? e.getMessage() : "null"));
        }
    }

    @PatchMapping("/{projectId}")
    public ResponseEntity<?> updateProject(@PathVariable String projectId, @RequestBody Map<String, String> body) {
        try {
            String jiraHost = body.getOrDefault("jiraHost", "");
            String jiraToken = body.getOrDefault("jiraToken", "");
            String gitRepoUrl = body.getOrDefault("gitRepoUrl", "");
            ProjectEntity project = projectService.updateProject(projectId, jiraHost, jiraToken, gitRepoUrl);
            return ResponseEntity.ok(project);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("error", e.getClass().getName(), "message", e.getMessage() != null ? e.getMessage() : "null"));
        }
    }

    @GetMapping("/{projectId}/dashboard")
    public ResponseEntity<?> getDashboard(@PathVariable String projectId) {
        return ResponseEntity.ok(graphService.getDashboard(projectId));
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> deleteProject(@PathVariable String projectId) {
        projectService.deleteProject(projectId);
        return ResponseEntity.noContent().build();
    }
}
