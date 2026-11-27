package com.aikg.model.dto;

import java.util.List;
import java.util.Map;

/**
 * DTO for graph visualization data — sent to the frontend
 * for rendering with vis-network or similar libraries.
 */
public class GraphDataDto {

    private List<GraphNodeDto> nodes;
    private List<GraphEdgeDto> edges;

    public GraphDataDto() {}
    public GraphDataDto(List<GraphNodeDto> nodes, List<GraphEdgeDto> edges) {
        this.nodes = nodes;
        this.edges = edges;
    }

    public static class GraphNodeDto {
        private String id;
        private String businessId;
        private String name;
        private String nameEn;
        private String nameJa;
        private String label;
        private String type;
        private String description;
        private String descriptionEn;
        private String descriptionJa;
        private double confidence;
        private String status;
        private String group; // for color grouping in vis-network
        private Map<String, Object> metadata;

        public GraphNodeDto() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getBusinessId() { return businessId; }
        public void setBusinessId(String businessId) { this.businessId = businessId; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getNameEn() { return nameEn; }
        public void setNameEn(String nameEn) { this.nameEn = nameEn; }
        public String getNameJa() { return nameJa; }
        public void setNameJa(String nameJa) { this.nameJa = nameJa; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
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
        public String getGroup() { return group; }
        public void setGroup(String group) { this.group = group; }
        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    }

    public static class GraphEdgeDto {
        private String id;
        private String from;
        private String to;
        private String label;
        private String relationshipType;
        private String trigger;
        private double confidence;
        private String status;

        public GraphEdgeDto() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getFrom() { return from; }
        public void setFrom(String from) { this.from = from; }
        public String getTo() { return to; }
        public void setTo(String to) { this.to = to; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getRelationshipType() { return relationshipType; }
        public void setRelationshipType(String relationshipType) { this.relationshipType = relationshipType; }
        public String getTrigger() { return trigger; }
        public void setTrigger(String trigger) { this.trigger = trigger; }
        public double getConfidence() { return confidence; }
        public void setConfidence(double confidence) { this.confidence = confidence; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }

    public List<GraphNodeDto> getNodes() { return nodes; }
    public void setNodes(List<GraphNodeDto> nodes) { this.nodes = nodes; }
    public List<GraphEdgeDto> getEdges() { return edges; }
    public void setEdges(List<GraphEdgeDto> edges) { this.edges = edges; }
}
