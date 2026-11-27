package com.aikg.model.jira;

/**
 * Result of AI‑driven matching between a Requirement node and a Jira issue.
 */
public class JiraMatchResult {
    private String requirementBusinessId;
    private String jiraIssueKey;
    private double confidence; // 0.0 – 1.0
    private String matchReason;

    public String getRequirementBusinessId() { return requirementBusinessId; }
    public void setRequirementBusinessId(String requirementBusinessId) { this.requirementBusinessId = requirementBusinessId; }
    public String getJiraIssueKey() { return jiraIssueKey; }
    public void setJiraIssueKey(String jiraIssueKey) { this.jiraIssueKey = jiraIssueKey; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public String getMatchReason() { return matchReason; }
    public void setMatchReason(String matchReason) { this.matchReason = matchReason; }
}
