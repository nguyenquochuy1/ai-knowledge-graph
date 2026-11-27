package com.aikg.model.node;

import com.aikg.model.relationship.SourceEvidence;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Property;
import org.springframework.data.neo4j.core.support.UUIDStringGenerator;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Base graph node — every entity in the Knowledge Graph is a KnowledgeNode.
 * Stores the node's identity, type, source evidence, confidence, and status.
 */
@Node("KnowledgeNode")
public class KnowledgeNode {

    @Id
    @GeneratedValue(UUIDStringGenerator.class)
    private String id;

    /** Business ID from the source document, e.g. "SCR-004", "REQ-023" */
    @Property("businessId")
    private String businessId;

    @Property("type")
    private String type;

    @Property("name")
    private String name;

    @Property("nameEn")
    private String nameEn;

    @Property("nameJa")
    private String nameJa;

    @Property("description")
    private String description;

    @Property("descriptionEn")
    private String descriptionEn;

    @Property("descriptionJa")
    private String descriptionJa;

    @Property("projectId")
    private String projectId;

    @Property("documentId")
    private String documentId;

    /** AI confidence score 0.0 – 1.0 */
    @Property("confidence")
    private double confidence = 1.0;

    /** FACT | AI_SUGGESTED | HUMAN_VERIFIED | REJECTED */
    @Property("status")
    private String status = "AI_SUGGESTED";

    // Source Evidence fields stored as flat properties
    @Property("sourceDocument")
    private String sourceDocument;

    @Property("sourcePage")
    private Integer sourcePage;

    @Property("sourceSection")
    private String sourceSection;

    @Property("sourceTextReference")
    private String sourceTextReference;

    @Property("sourceJiraKey")
    private String sourceJiraKey;

    @Property("sourceField")
    private String sourceField;

    @Property("createdAt")
    private LocalDateTime createdAt;

    @Property("updatedAt")
    private LocalDateTime updatedAt;

    /** Flexible metadata for type-specific properties */
    @org.springframework.data.neo4j.core.schema.CompositeProperty
    private Map<String, Object> metadata = new HashMap<>();

    public KnowledgeNode() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public KnowledgeNode(String businessId, String type, String name) {
        this();
        this.businessId = businessId;
        this.type = type;
        this.name = name;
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

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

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

    public String getSourceField() { return sourceField; }
    public void setSourceField(String sourceField) { this.sourceField = sourceField; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }

    public void addMetadata(String key, Object value) {
        this.metadata.put(key, value);
    }

    /** Convenience: create SourceEvidence from this node's evidence fields */
    public SourceEvidence getSourceEvidence() {
        SourceEvidence evidence = new SourceEvidence();
        evidence.setDocument(this.sourceDocument);
        evidence.setPage(this.sourcePage);
        evidence.setSection(this.sourceSection);
        evidence.setTextReference(this.sourceTextReference);
        evidence.setJiraKey(this.sourceJiraKey);
        evidence.setField(this.sourceField);
        return evidence;
    }

    public void setSourceEvidence(SourceEvidence evidence) {
        if (evidence != null) {
            this.sourceDocument = evidence.getDocument();
            this.sourcePage = evidence.getPage();
            this.sourceSection = evidence.getSection();
            this.sourceTextReference = evidence.getTextReference();
            this.sourceJiraKey = evidence.getJiraKey();
            this.sourceField = evidence.getField();
        }
    }
}
