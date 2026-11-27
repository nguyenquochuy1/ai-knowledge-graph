package com.aikg.model.dto;

import java.util.List;
import java.util.Map;

/**
 * DTO for the Project Dashboard (spec Section 17.1).
 * Aggregates counts, AI issues, and coverage stats.
 */
public class DashboardDto {

    private String projectId;
    private String projectName;
    private Map<String, Long> nodeCounts;
    private List<AiIssue> aiIssues;
    private CoverageStats coverage;

    public DashboardDto() {}

    // --- Nested classes ---

    public static class AiIssue {
        private String type; // UNMAPPED_REQUIREMENT, POSSIBLE_CONFLICT, LOW_CONFIDENCE
        private String message;
        private String nodeId;
        private String nodeBusinessId;
        private double confidence;

        public AiIssue() {}
        public AiIssue(String type, String message) {
            this.type = type;
            this.message = message;
        }

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public String getNodeId() { return nodeId; }
        public void setNodeId(String nodeId) { this.nodeId = nodeId; }
        public String getNodeBusinessId() { return nodeBusinessId; }
        public void setNodeBusinessId(String nodeBusinessId) { this.nodeBusinessId = nodeBusinessId; }
        public double getConfidence() { return confidence; }
        public void setConfidence(double confidence) { this.confidence = confidence; }
    }

    public static class CoverageStats {
        private double requirementCoverage;
        private double testCoverage;
        private long totalRelationships;
        private long verifiedRelationships;
        private long suggestedRelationships;

        public CoverageStats() {}

        public double getRequirementCoverage() { return requirementCoverage; }
        public void setRequirementCoverage(double requirementCoverage) { this.requirementCoverage = requirementCoverage; }
        public double getTestCoverage() { return testCoverage; }
        public void setTestCoverage(double testCoverage) { this.testCoverage = testCoverage; }
        public long getTotalRelationships() { return totalRelationships; }
        public void setTotalRelationships(long totalRelationships) { this.totalRelationships = totalRelationships; }
        public long getVerifiedRelationships() { return verifiedRelationships; }
        public void setVerifiedRelationships(long verifiedRelationships) { this.verifiedRelationships = verifiedRelationships; }
        public long getSuggestedRelationships() { return suggestedRelationships; }
        public void setSuggestedRelationships(long suggestedRelationships) { this.suggestedRelationships = suggestedRelationships; }
    }

    // --- Getters and Setters ---

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public Map<String, Long> getNodeCounts() { return nodeCounts; }
    public void setNodeCounts(Map<String, Long> nodeCounts) { this.nodeCounts = nodeCounts; }
    public List<AiIssue> getAiIssues() { return aiIssues; }
    public void setAiIssues(List<AiIssue> aiIssues) { this.aiIssues = aiIssues; }
    public CoverageStats getCoverage() { return coverage; }
    public void setCoverage(CoverageStats coverage) { this.coverage = coverage; }
}
