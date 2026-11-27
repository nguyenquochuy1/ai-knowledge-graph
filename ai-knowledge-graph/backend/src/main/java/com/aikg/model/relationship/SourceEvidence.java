package com.aikg.model.relationship;

/**
 * Source evidence for traceability — tracks where AI extracted
 * a node or relationship from (document page, Jira ticket, etc.).
 * 
 * Per spec Section 10: "Every AI-generated node or relationship
 * should retain evidence."
 */
public class SourceEvidence {

    private String document;
    private Integer page;
    private String section;
    private String textReference;
    private String jiraKey;
    private String field;

    public SourceEvidence() {}

    public SourceEvidence(String document, Integer page, String section, String textReference) {
        this.document = document;
        this.page = page;
        this.section = section;
        this.textReference = textReference;
    }

    public static SourceEvidence fromDocument(String document, Integer page, String section) {
        SourceEvidence evidence = new SourceEvidence();
        evidence.setDocument(document);
        evidence.setPage(page);
        evidence.setSection(section);
        return evidence;
    }

    public static SourceEvidence fromJira(String jiraKey, String field) {
        SourceEvidence evidence = new SourceEvidence();
        evidence.setJiraKey(jiraKey);
        evidence.setField(field);
        return evidence;
    }

    // --- Getters and Setters ---

    public String getDocument() { return document; }
    public void setDocument(String document) { this.document = document; }

    public Integer getPage() { return page; }
    public void setPage(Integer page) { this.page = page; }

    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }

    public String getTextReference() { return textReference; }
    public void setTextReference(String textReference) { this.textReference = textReference; }

    public String getJiraKey() { return jiraKey; }
    public void setJiraKey(String jiraKey) { this.jiraKey = jiraKey; }

    public String getField() { return field; }
    public void setField(String field) { this.field = field; }
}
