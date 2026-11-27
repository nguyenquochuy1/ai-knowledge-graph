package com.aikg.model.dto;

/**
 * Represents a detected gap (missing requirement or unmatched Jira issue).
 */
public class GapDto {
    private String type;          // "MISSING_REQUIREMENT" or "UNMATCHED_JIRA" or "LOW_CONFIDENCE_MATCH"
    private String referenceId;   // businessId or jiraKey
    private String description;
    private double confidence;

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
}
