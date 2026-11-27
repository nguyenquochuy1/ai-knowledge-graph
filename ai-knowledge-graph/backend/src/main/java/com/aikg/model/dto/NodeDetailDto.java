package com.aikg.model.dto;

import com.aikg.model.relationship.SourceEvidence;

import java.util.List;
import java.util.Map;

/**
 * DTO for Node Detail panel (spec Section 17.3).
 * Shows all information about a single node: its properties,
 * connected nodes, source evidence, etc.
 */
public class NodeDetailDto {

    private String id;
    private String businessId;
    private String type;
    private String name;
    private String nameEn;
    private String nameJa;
    private String description;
    private String descriptionEn;
    private String descriptionJa;
    private double confidence;
    private String status;
    private SourceEvidence sourceEvidence;
    private Map<String, Object> metadata;
    private java.time.LocalDateTime createdAt;
    private java.time.LocalDateTime updatedAt;

    // Connected nodes grouped by relationship type
    private List<RelatedNodeDto> requirements;
    private List<RelatedNodeDto> screens;
    private List<RelatedNodeDto> jiraTasks;
    private List<RelatedNodeDto> apis;
    private List<RelatedNodeDto> services;
    private List<RelatedNodeDto> databases;
    private List<RelatedNodeDto> tests;
    private List<RelatedNodeDto> allRelated;

    public NodeDetailDto() {}

    public static class RelatedNodeDto {
        private String id;
        private String businessId;
        private String name;
        private String type;
        private String relationshipType;
        private String trigger;
        private double confidence;
        private String status;

        public RelatedNodeDto() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getBusinessId() { return businessId; }
        public void setBusinessId(String businessId) { this.businessId = businessId; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getRelationshipType() { return relationshipType; }
        public void setRelationshipType(String relationshipType) { this.relationshipType = relationshipType; }
        public String getTrigger() { return trigger; }
        public void setTrigger(String trigger) { this.trigger = trigger; }
        public double getConfidence() { return confidence; }
        public void setConfidence(double confidence) { this.confidence = confidence; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }

    // --- Getters and Setters ---

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBusinessId() { return businessId; }
    public void setBusinessId(String businessId) { this.businessId = businessId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public String getNameJa() { return nameJa; }
    public void setNameJa(String nameJa) { this.nameJa = nameJa; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getDescriptionEn() { return descriptionEn; }
    public void setDescriptionEn(String descriptionEn) { this.descriptionEn = descriptionEn; }
    public String getDescriptionJa() { return descriptionJa; }
    public void setDescriptionJa(String descriptionJa) { this.descriptionJa = descriptionJa; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public SourceEvidence getSourceEvidence() { return sourceEvidence; }
    public void setSourceEvidence(SourceEvidence sourceEvidence) { this.sourceEvidence = sourceEvidence; }
    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }

    public java.time.LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(java.time.LocalDateTime createdAt) { this.createdAt = createdAt; }

    public java.time.LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(java.time.LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<RelatedNodeDto> getRequirements() { return requirements; }
    public void setRequirements(List<RelatedNodeDto> requirements) { this.requirements = requirements; }
    public List<RelatedNodeDto> getScreens() { return screens; }
    public void setScreens(List<RelatedNodeDto> screens) { this.screens = screens; }
    public List<RelatedNodeDto> getJiraTasks() { return jiraTasks; }
    public void setJiraTasks(List<RelatedNodeDto> jiraTasks) { this.jiraTasks = jiraTasks; }
    public List<RelatedNodeDto> getApis() { return apis; }
    public void setApis(List<RelatedNodeDto> apis) { this.apis = apis; }
    public List<RelatedNodeDto> getServices() { return services; }
    public void setServices(List<RelatedNodeDto> services) { this.services = services; }
    public List<RelatedNodeDto> getDatabases() { return databases; }
    public void setDatabases(List<RelatedNodeDto> databases) { this.databases = databases; }
    public List<RelatedNodeDto> getTests() { return tests; }
    public void setTests(List<RelatedNodeDto> tests) { this.tests = tests; }
    public List<RelatedNodeDto> getAllRelated() { return allRelated; }
    public void setAllRelated(List<RelatedNodeDto> allRelated) { this.allRelated = allRelated; }
}
