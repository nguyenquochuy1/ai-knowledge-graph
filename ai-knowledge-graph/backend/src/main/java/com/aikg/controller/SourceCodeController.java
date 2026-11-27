package com.aikg.controller;

import com.aikg.service.git.CodeParserService;
import com.aikg.service.git.GitService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/source")
public class SourceCodeController {

    private final GitService gitService;
    private final CodeParserService codeParserService;

    public SourceCodeController(GitService gitService, CodeParserService codeParserService) {
        this.gitService = gitService;
        this.codeParserService = codeParserService;
    }

    /**
     * Endpoint to clone/pull repository and parse the commit history.
     */
    @PostMapping("/scan-commits")
    public ResponseEntity<Map<String, String>> scanCommits(@RequestParam String projectId) {
        try {
            gitService.scanRepository(projectId);
            return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Git commits scanned successfully"));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("status", "ERROR", "message", e.getMessage() != null ? e.getMessage() : "Unknown error"));
        }
    }

    /**
     * Endpoint to parse the source code files and extract classes/methods.
     */
    @PostMapping("/scan-code")
    public ResponseEntity<Map<String, String>> scanCode(@RequestParam String projectId) {
        try {
            codeParserService.scanSourceCode(projectId);
            return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Source code parsed successfully"));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("status", "ERROR", "message", e.getMessage() != null ? e.getMessage() : "Unknown error"));
        }
    }
}

