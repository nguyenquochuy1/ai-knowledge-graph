package com.aikg.repository;

import com.aikg.model.node.KnowledgeNode;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Neo4j repository for KnowledgeNode CRUD and graph queries.
 */
@Repository
public interface KnowledgeNodeRepository extends Neo4jRepository<KnowledgeNode, String> {

    /** Find node by its business ID (e.g. "SCR-004", "REQ-023") */
    Optional<KnowledgeNode> findByBusinessId(String businessId);

    /** Find all nodes of a specific type */
    List<KnowledgeNode> findByType(String type);

    /** Find all nodes in a project */
    List<KnowledgeNode> findByProjectId(String projectId);

    /** Find all nodes in a project of a specific type */
    List<KnowledgeNode> findByProjectIdAndType(String projectId, String type);

    /** Search nodes by name (case-insensitive) */
    @Query("MATCH (n:KnowledgeNode) WHERE n.projectId = $projectId AND toLower(n.name) CONTAINS toLower($search) RETURN n")
    List<KnowledgeNode> searchByName(@Param("projectId") String projectId, @Param("search") String search);

    /** Count nodes by type for a project */
    @Query("MATCH (n:KnowledgeNode) WHERE n.projectId = $projectId RETURN n.type AS type, count(n) AS count")
    List<Map<String, Object>> countByTypeForProject(@Param("projectId") String projectId);

    /** Find related nodes connected to a given node */
    @Query("MATCH (n:KnowledgeNode {id: $nodeId})-[r]->(m:KnowledgeNode) RETURN m")
    List<KnowledgeNode> findRelatedNodes(@Param("nodeId") String nodeId);

    /** Find all incoming relationships to a node */
    @Query("MATCH (m:KnowledgeNode)-[r]->(n:KnowledgeNode {id: $nodeId}) RETURN m")
    List<KnowledgeNode> findNodesPointingTo(@Param("nodeId") String nodeId);

    /** Get full graph data for a project — nodes */
    @Query("MATCH (n:KnowledgeNode) WHERE n.projectId = $projectId RETURN n")
    List<KnowledgeNode> findAllNodesForProject(@Param("projectId") String projectId);

    /** Impact analysis: find all nodes reachable from a given node */
    @Query("MATCH (start:KnowledgeNode {id: $nodeId})-[r*1..5]->(affected:KnowledgeNode) RETURN DISTINCT affected")
    List<KnowledgeNode> findImpactedNodes(@Param("nodeId") String nodeId);

    /** Find nodes with low confidence (needs review) */
    @Query("MATCH (n:KnowledgeNode) WHERE n.projectId = $projectId AND n.confidence < $threshold RETURN n")
    List<KnowledgeNode> findLowConfidenceNodes(@Param("projectId") String projectId, @Param("threshold") double threshold);

    /** Find nodes with AI_SUGGESTED status (pending review) */
    @Query("MATCH (n:KnowledgeNode) WHERE n.projectId = $projectId AND n.status = 'AI_SUGGESTED' RETURN n")
    List<KnowledgeNode> findAiSuggestedNodes(@Param("projectId") String projectId);

    /** Delete all nodes for a project */
    @Query("MATCH (n:KnowledgeNode) WHERE n.projectId = $projectId DETACH DELETE n")
    void deleteByProjectId(@Param("projectId") String projectId);
}
