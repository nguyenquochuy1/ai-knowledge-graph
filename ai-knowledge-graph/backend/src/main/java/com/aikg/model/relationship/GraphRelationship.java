package com.aikg.model.relationship;

import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.RelationshipProperties;
import org.springframework.data.neo4j.core.schema.TargetNode;
import org.springframework.data.neo4j.core.support.UUIDStringGenerator;

import com.aikg.model.node.KnowledgeNode;

import java.time.LocalDateTime;

/**
 * Relationship properties between KnowledgeNodes in the graph.
 * Stores the relationship type, confidence, status, trigger, and source evidence.
 */
@RelationshipProperties
public class GraphRelationship {

    @Id @GeneratedValue
    private Long id;

    @TargetNode
    private KnowledgeNode target;

    private String relationshipType;

    /** What triggered this navigation/relationship, e.g. "ADD_CART", "CHECKOUT" */
    private String trigger;

    /** AI confidence score 0.0 – 1.0 */
    private double confidence = 1.0;

    /** AI_SUGGESTED | HUMAN_VERIFIED | REJECTED | AUTO_CONFIRMED */
    private String status = "AI_SUGGESTED";

    // Source Evidence
    private String sourceDocument;
    private Integer sourcePage;
    private String sourceSection;
    private String sourceTextReference;
    private String sourceJiraKey;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public GraphRelationship() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public GraphRelationship(KnowledgeNode target, String relationshipType) {
        this();
        this.target = target;
        this.relationshipType = relationshipType;
    }

    public GraphRelationship(KnowledgeNode target, String relationshipType, double confidence) {
        this(target, relationshipType);
        this.confidence = confidence;
    }

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public KnowledgeNode getTarget() { return target; }
    public void setTarget(KnowledgeNode target) { this.target = target; }

    public String getRelationshipType() { return relationshipType; }
    public void setRelationshipType(String relationshipType) { this.relationshipType = relationshipType; }

    public String getTrigger() { return trigger; }
    public void setTrigger(String trigger) { this.trigger = trigger; }

    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getSourceDocument() { return sourceDocument; }
    public void setSourceDocument(String sourceDocument) { this.sourceDocument = sourceDocument; }

    public Integer getSourcePage() { return sourcePage; }
    public void setSourcePage(Integer sourcePage) { this.sourcePage = sourcePage; }

    public String getSourceSection() { return sourceSection; }
    public void setSourceSection(String sourceSection) { this.sourceSection = sourceSection; }

    public String getSourceTextReference() { return sourceTextReference; }
    public void setSourceTextReference(String sourceTextReference) { this.sourceTextReference = sourceTextReference; }

    public String getSourceJiraKey() { return sourceJiraKey; }
    public void setSourceJiraKey(String sourceJiraKey) { this.sourceJiraKey = sourceJiraKey; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public void setSourceEvidence(SourceEvidence evidence) {
        if (evidence != null) {
            this.sourceDocument = evidence.getDocument();
            this.sourcePage = evidence.getPage();
            this.sourceSection = evidence.getSection();
            this.sourceTextReference = evidence.getTextReference();
            this.sourceJiraKey = evidence.getJiraKey();
        }
    }
}
