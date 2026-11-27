package com.aikg.model.node;

/**
 * All possible node types in the Knowledge Graph.
 * MVP starts with a subset; full list for all 4 phases.
 */
public enum NodeType {
    // Phase 1 — MVP
    PROJECT,
    DOCUMENT,
    SCREEN,
    REQUIREMENT,
    BUSINESS_RULE,
    API,
    SERVICE,
    DATABASE,
    TABLE,
    TEST_CASE,
    USER,
    ACTION,

    // Phase 2 — Jira
    JIRA_EPIC,
    JIRA_STORY,
    JIRA_TASK,
    JIRA_BUG,

    // Phase 3 — Source Code
    SOURCE_FILE,
    CLASS,
    METHOD,
    GIT_COMMIT
}
