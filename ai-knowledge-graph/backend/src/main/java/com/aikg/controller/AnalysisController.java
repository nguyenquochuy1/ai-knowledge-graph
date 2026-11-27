package com.aikg.controller;

import com.aikg.model.dto.GapDto;
import com.aikg.model.node.KnowledgeNode;
import com.aikg.service.analysis.ConflictDetectionService;
import com.aikg.service.analysis.CoverageService;
import com.aikg.service.analysis.ImpactAnalysisService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final ImpactAnalysisService impactService;
    private final CoverageService coverageService;
    private final ConflictDetectionService conflictService;

    public AnalysisController(ImpactAnalysisService impactService, 
                              CoverageService coverageService, 
                              ConflictDetectionService conflictService) {
        this.impactService = impactService;
        this.coverageService = coverageService;
        this.conflictService = conflictService;
    }

    @GetMapping("/impact/{nodeId}")
    public List<KnowledgeNode> getImpact(@PathVariable String nodeId) {
        return impactService.analyzeImpact(nodeId);
    }

    @GetMapping("/coverage")
    public Map<String, Object> getCoverage(@RequestParam String projectId) {
        return coverageService.getCoverageMetrics(projectId);
    }

    @GetMapping("/conflicts")
    public List<GapDto> getConflicts(@RequestParam String projectId) {
        return conflictService.detectConflicts(projectId);
    }
}
