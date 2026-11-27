package com.aikg.model.jira;

/**
 * Minimal representation of a Jira project used for linking issues to a project node.
 */
public class JiraProject {
    private String id;
    private String key;
    private String name;

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
