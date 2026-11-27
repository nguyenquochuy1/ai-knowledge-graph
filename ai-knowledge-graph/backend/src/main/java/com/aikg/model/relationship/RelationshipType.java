package com.aikg.model.relationship;

/**
 * All possible relationship types in the Knowledge Graph.
 */
public enum RelationshipType {
    // Screen relationships
    NAVIGATES_TO,
    IMPLEMENTS,
    CALLS,
    USES,
    READS,
    WRITES,
    VERIFIED_BY,

    // Requirement relationships
    DEFINED_IN,
    IMPLEMENTED_BY,
    RELATED_TO,

    // Jira relationships
    RELATES_TO,
    ASSIGNED_TO,
    CREATED_FROM,

    // API relationships
    CALLED_BY,

    // Source Code relationships
    CONTAINS,
    MODIFIED_BY,

    // Generic
    DEPENDS_ON,
    PART_OF,
    TESTED_BY,
    DOCUMENTED_IN
}
