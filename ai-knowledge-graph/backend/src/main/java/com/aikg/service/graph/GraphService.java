package com.aikg.service.graph;

import com.aikg.model.dto.DashboardDto;
import com.aikg.model.dto.GraphDataDto;
import com.aikg.model.dto.NodeDetailDto;
import com.aikg.model.node.KnowledgeNode;
import com.aikg.repository.KnowledgeNodeRepository;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Core service for Knowledge Graph operations.
 * Manages nodes, relationships, traversals, and dashboard data.
 */
@Service
public class GraphService {

    private static final Logger log = LoggerFactory.getLogger(GraphService.class);

    private final KnowledgeNodeRepository nodeRepository;
    private final Driver neo4jDriver;

    public GraphService(KnowledgeNodeRepository nodeRepository, Driver neo4jDriver) {
        this.nodeRepository = nodeRepository;
        this.neo4jDriver = neo4jDriver;
    }

    // ==================== Node Operations ====================

    public KnowledgeNode saveNode(KnowledgeNode node) {
        node.setUpdatedAt(LocalDateTime.now());
        if (node.getCreatedAt() == null) {
            node.setCreatedAt(LocalDateTime.now());
        }
        return nodeRepository.save(node);
    }

    public Optional<KnowledgeNode> findById(String id) {
        return nodeRepository.findById(id);
    }

    public Optional<KnowledgeNode> findByBusinessId(String businessId) {
        return nodeRepository.findByBusinessId(businessId);
    }

    public List<KnowledgeNode> findByProject(String projectId) {
        return nodeRepository.findByProjectId(projectId);
    }

    public List<KnowledgeNode> findByProjectAndType(String projectId, String type) {
        return nodeRepository.findByProjectIdAndType(projectId, type);
    }

    public List<KnowledgeNode> searchNodes(String projectId, String query) {
        return nodeRepository.searchByName(projectId, query);
    }

    public void deleteNode(String id) {
        nodeRepository.deleteById(id);
    }

    public void deleteGraphByProjectId(String projectId) {
        nodeRepository.deleteByProjectId(projectId);
    }

    public void deleteDocumentNodes(String documentId) {
        try (Session session = neo4jDriver.session()) {
            String cypher = "MATCH (d:KnowledgeNode {businessId: $documentId, type: 'DOCUMENT'}) " +
                            "OPTIONAL MATCH (n)-[r:DEFINED_IN]->(d) " +
                            "DELETE r " +
                            "WITH n, d " +
                            "OPTIONAL MATCH (n)-[:DEFINED_IN]->(other:KnowledgeNode {type: 'DOCUMENT'}) " +
                            "WITH n, d, count(other) AS otherDocs " +
                            "WHERE n IS NOT NULL AND otherDocs = 0 " +
                            "DETACH DELETE n " +
                            "WITH d " +
                            "DETACH DELETE d";
            session.run(cypher, Values.parameters("documentId", documentId));
        }
    }

    public KnowledgeNode updateNodeName(String id, String newName) {
        Optional<KnowledgeNode> nodeOpt = nodeRepository.findById(id);
        if (nodeOpt.isPresent()) {
            KnowledgeNode node = nodeOpt.get();
            node.setName(newName);
            node.setUpdatedAt(LocalDateTime.now());
            return nodeRepository.save(node);
        }
        throw new NoSuchElementException("Node not found: " + id);
    }

    /** Update node status (HUMAN_VERIFIED, REJECTED, etc.) */
    public KnowledgeNode updateNodeStatus(String id, String status) {
        Optional<KnowledgeNode> nodeOpt = nodeRepository.findById(id);
        if (nodeOpt.isPresent()) {
            KnowledgeNode node = nodeOpt.get();
            node.setStatus(status);
            node.setUpdatedAt(LocalDateTime.now());
            return nodeRepository.save(node);
        }
        throw new NoSuchElementException("Node not found: " + id);
    }

    // ==================== Relationship Operations ====================

    /**
     * Create a relationship between two nodes using Cypher.
     * Neo4j SDN doesn't natively support dynamic relationship types,
     * so we use the Driver directly.
     */
    public boolean createRelationship(
            String sourceBusinessId, String targetBusinessId,
            String relationshipType, String trigger,
            double confidence, String status, String projectId) {

        String cypher = """
                MATCH (source:KnowledgeNode {businessId: $sourceId, projectId: $projectId})
                MATCH (target:KnowledgeNode {businessId: $targetId, projectId: $projectId})
                MERGE (source)-[r:RELATES {type: $relType}]->(target)
                SET r.relationshipType = $relType,
                    r.trigger = $trigger,
                    r.confidence = $confidence,
                    r.status = $status,
                    r.createdAt = datetime()
                RETURN r
                """;

        try (Session session = neo4jDriver.session()) {
            var result = session.run(cypher, Values.parameters(
                    "sourceId", sourceBusinessId,
                    "targetId", targetBusinessId,
                    "projectId", projectId,
                    "relType", relationshipType,
                    "trigger", trigger != null ? trigger : "",
                    "confidence", confidence,
                    "status", status
            ));
            boolean created = result.hasNext();
            if (created) {
                log.debug("Created relationship: {} -[{}]-> {}",
                        sourceBusinessId, relationshipType, targetBusinessId);
            } else {
                log.warn("Could not create relationship: {} -[{}]-> {} (nodes not found?)",
                        sourceBusinessId, relationshipType, targetBusinessId);
            }
            return created;
        } catch (Exception e) {
            log.error("Failed to create relationship: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Create a relationship using internal Neo4j element IDs.
     * Used by the frontend manual "Add Relationship" feature.
     */
    public boolean createRelationshipById(String sourceId, String targetId, String relationshipType) {
        String cypher = """
                MATCH (source:KnowledgeNode {id: $sourceId})
                MATCH (target:KnowledgeNode {id: $targetId})
                MERGE (source)-[r:RELATES {type: $relType}]->(target)
                SET r.relationshipType = $relType,
                    r.trigger = 'Manual',
                    r.confidence = 1.0,
                    r.status = 'HUMAN_VERIFIED',
                    r.createdAt = datetime()
                RETURN r
                """;

        try (Session session = neo4jDriver.session()) {
            var result = session.run(cypher, Values.parameters(
                    "sourceId", sourceId,
                    "targetId", targetId,
                    "relType", relationshipType
            ));
            return result.hasNext();
        } catch (Exception e) {
            log.error("Failed to create relationship by ID: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Delete an edge by its internal elementId.
     */
    public boolean deleteEdge(String edgeId) {
        String cypher = "MATCH ()-[r]->() WHERE elementId(r) = $edgeId DELETE r";
        try (Session session = neo4jDriver.session()) {
            var result = session.run(cypher, Values.parameters("edgeId", edgeId));
            return result.consume().counters().relationshipsDeleted() > 0;
        } catch (Exception e) {
            log.error("Failed to delete relationship: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Update an edge's relationshipType.
     * We have to recreate the edge since Neo4j relationship types are immutable.
     */
    public boolean updateEdgeType(String edgeId, String newType) {
        String cypher = """
                MATCH ()-[r]->()
                WHERE elementId(r) = $edgeId
                SET r.type = $newType, r.relationshipType = $newType
                RETURN r
                """;
        try (Session session = neo4jDriver.session()) {
            var result = session.run(cypher, Values.parameters(
                    "edgeId", edgeId,
                    "newType", newType
            ));
            return result.hasNext();
        } catch (Exception e) {
            log.error("Failed to update relationship type: {}", e.getMessage());
            return false;
        }
    }

    // ==================== Graph Data for Visualization ====================

    /**
     * Get full graph data for visualization (nodes + edges).
     */
    public GraphDataDto getGraphData(String projectId, List<String> typeFilters) {
        // Get nodes
        List<KnowledgeNode> nodes;
        if (typeFilters != null && !typeFilters.isEmpty()) {
            nodes = new ArrayList<>();
            for (String type : typeFilters) {
                nodes.addAll(nodeRepository.findByProjectIdAndType(projectId, type));
            }
        } else {
            nodes = nodeRepository.findAllNodesForProject(projectId);
        }

        // Convert nodes to DTOs
        List<GraphDataDto.GraphNodeDto> nodeDtos = nodes.stream().map(n -> {
            GraphDataDto.GraphNodeDto dto = new GraphDataDto.GraphNodeDto();
            dto.setId(n.getId());
            dto.setBusinessId(n.getBusinessId());
            dto.setName(n.getName());
            dto.setNameEn(n.getNameEn());
            dto.setNameJa(n.getNameJa());
            dto.setLabel(n.getBusinessId() + "\n" + (n.getName() != null ? n.getName() : ""));
            dto.setType(n.getType());
            dto.setDescription(n.getDescription());
            dto.setDescriptionEn(n.getDescriptionEn());
            dto.setDescriptionJa(n.getDescriptionJa());
            dto.setConfidence(n.getConfidence());
            dto.setStatus(n.getStatus());
            dto.setGroup(n.getType()); // Group by type for coloring
            dto.setMetadata(n.getMetadata());
            return dto;
        }).collect(Collectors.toList());

        // Get edges via Cypher
        List<GraphDataDto.GraphEdgeDto> edgeDtos = getEdgesForProject(projectId, typeFilters);

        // --- Fix: Ensure PROJECT node exists in the view, and link it to floating nodes ---
        boolean hasProjectNode = nodeDtos.stream().anyMatch(n -> "PROJECT".equals(n.getType()));
        String actualProjectNodeId = projectId;
        
        if (!hasProjectNode && (typeFilters == null || typeFilters.isEmpty() || typeFilters.contains("PROJECT"))) {
            GraphDataDto.GraphNodeDto projDto = new GraphDataDto.GraphNodeDto();
            projDto.setId(projectId); // We use businessId as the ID if we artificially create it
            projDto.setBusinessId(projectId);
            projDto.setName("Project " + projectId);
            projDto.setLabel(projectId + "\nProject Root");
            projDto.setType("PROJECT");
            projDto.setConfidence(1.0);
            projDto.setStatus("FACT");
            projDto.setGroup("PROJECT");
            nodeDtos.add(projDto);
        } else {
            // Find the actual internal ID of the PROJECT node
            for (GraphDataDto.GraphNodeDto n : nodeDtos) {
                if ("PROJECT".equals(n.getType())) {
                    actualProjectNodeId = n.getId();
                    break;
                }
            }
        }

        // Auto-link floating nodes (nodes with no incoming/outgoing edges) to the PROJECT node
        Set<String> connectedNodes = new HashSet<>();
        for (GraphDataDto.GraphEdgeDto e : edgeDtos) {
            connectedNodes.add(e.getFrom());
            connectedNodes.add(e.getTo());
        }

        for (GraphDataDto.GraphNodeDto n : nodeDtos) {
            if ("PROJECT".equals(n.getType())) continue;
            
            // Connect Project node to entry point nodes (Documents, Jira Tasks) or isolated nodes
            boolean isEntryPoint = "DOCUMENT".equals(n.getType()) || "JIRA_TASK".equals(n.getType());
            boolean isIsolated = !connectedNodes.contains(n.getId());
            
            if (isEntryPoint || isIsolated) {
                GraphDataDto.GraphEdgeDto link = new GraphDataDto.GraphEdgeDto();
                link.setId("project-link-" + n.getId());
                link.setFrom(actualProjectNodeId); // Use actual internal ID
                link.setTo(n.getId());   // to the node
                link.setRelationshipType("CONTAINS");
                link.setLabel("CONTAINS");
                link.setConfidence(1.0);
                link.setStatus("FACT");
                edgeDtos.add(link);
            }
        }

        return new GraphDataDto(nodeDtos, edgeDtos);
    }

    private List<GraphDataDto.GraphEdgeDto> getEdgesForProject(
            String projectId, List<String> typeFilters) {
        List<GraphDataDto.GraphEdgeDto> edges = new ArrayList<>();

        String cypher;
        if (typeFilters != null && !typeFilters.isEmpty()) {
            cypher = """
                    MATCH (s:KnowledgeNode)-[r:RELATES]->(t:KnowledgeNode)
                    WHERE s.projectId = $projectId
                      AND s.type IN $types AND t.type IN $types
                    RETURN s.id AS sourceId, t.id AS targetId,
                           elementId(r) AS edgeId,
                           r.relationshipType AS relType, r.trigger AS trigger,
                           r.confidence AS confidence, r.status AS status
                    """;
        } else {
            cypher = """
                    MATCH (s:KnowledgeNode)-[r:RELATES]->(t:KnowledgeNode)
                    WHERE s.projectId = $projectId
                    RETURN s.id AS sourceId, t.id AS targetId,
                           elementId(r) AS edgeId,
                           r.relationshipType AS relType, r.trigger AS trigger,
                           r.confidence AS confidence, r.status AS status
                    """;
        }

        try (Session session = neo4jDriver.session()) {
            var result = session.run(cypher, Values.parameters(
                    "projectId", projectId,
                    "types", typeFilters != null ? typeFilters : List.of()
            ));

            while (result.hasNext()) {
                Record record = result.next();
                GraphDataDto.GraphEdgeDto edge = new GraphDataDto.GraphEdgeDto();
                edge.setId(record.get("edgeId").asString());
                edge.setFrom(record.get("sourceId").asString());
                edge.setTo(record.get("targetId").asString());
                edge.setRelationshipType(record.get("relType").asString(null));
                edge.setLabel(record.get("relType").asString(""));
                edge.setTrigger(record.get("trigger").asString(null));
                edge.setConfidence(record.get("confidence").asDouble(1.0));
                edge.setStatus(record.get("status").asString("AI_SUGGESTED"));
                edges.add(edge);
            }
        } catch (Exception e) {
            log.error("Failed to get edges: {}", e.getMessage());
        }

        return edges;
    }

    // ==================== Dashboard ====================

    public DashboardDto getDashboard(String projectId) {
        DashboardDto dashboard = new DashboardDto();
        dashboard.setProjectId(projectId);

        // Node counts by type
        Map<String, Long> counts = new LinkedHashMap<>();
        
        try (Session session = neo4jDriver.session()) {
            var result = session.run("MATCH (n:KnowledgeNode) WHERE n.projectId = $projectId RETURN n.type AS type, count(n) AS count",
                    Values.parameters("projectId", projectId));
            while (result.hasNext()) {
                Record record = result.next();
                String type = record.get("type").asString(null);
                long count = record.get("count").asLong(0L);
                if (type != null) {
                    counts.put(type, count);
                }
            }
        } catch (Exception e) {
            log.error("Failed to get node counts: {}", e.getMessage());
        }
        
        dashboard.setNodeCounts(counts);

        // AI Issues
        List<DashboardDto.AiIssue> issues = new ArrayList<>();

        // Low confidence nodes
        List<KnowledgeNode> lowConfidence = nodeRepository.findLowConfidenceNodes(projectId, 0.6);
        for (KnowledgeNode n : lowConfidence) {
            DashboardDto.AiIssue issue = new DashboardDto.AiIssue();
            issue.setType("LOW_CONFIDENCE");
            issue.setMessage(n.getBusinessId() + " (" + n.getName() + ") has low confidence: "
                    + String.format("%.0f%%", n.getConfidence() * 100));
            issue.setNodeId(n.getId());
            issue.setNodeBusinessId(n.getBusinessId());
            issue.setConfidence(n.getConfidence());
            issues.add(issue);
        }

        // Pending review nodes
        List<KnowledgeNode> pending = nodeRepository.findAiSuggestedNodes(projectId);
        long pendingCount = pending.size();
        if (pendingCount > 0) {
            DashboardDto.AiIssue issue = new DashboardDto.AiIssue();
            issue.setType("PENDING_REVIEW");
            issue.setMessage(pendingCount + " AI-suggested items pending review");
            issues.add(issue);
        }

        dashboard.setAiIssues(issues);

        return dashboard;
    }

    // ==================== Node Detail ====================

    public KnowledgeNode updateNodeDescription(String nodeId, String newDescription) {
        KnowledgeNode node = nodeRepository.findById(nodeId)
                .orElseThrow(() -> new NoSuchElementException("Node not found"));
        node.setDescription(newDescription);
        return saveNode(node);
    }

    public NodeDetailDto getNodeDetail(String nodeId) {
        KnowledgeNode node = nodeRepository.findById(nodeId)
                .orElseThrow(() -> new NoSuchElementException("Node not found: " + nodeId));

        NodeDetailDto detail = new NodeDetailDto();
        detail.setId(node.getId());
        detail.setBusinessId(node.getBusinessId());
        detail.setType(node.getType());
        detail.setName(node.getName());
        detail.setNameEn(node.getNameEn());
        detail.setNameJa(node.getNameJa());
        detail.setDescription(node.getDescription());
        detail.setDescriptionEn(node.getDescriptionEn());
        detail.setDescriptionJa(node.getDescriptionJa());
        detail.setConfidence(node.getConfidence());
        detail.setStatus(node.getStatus());
        detail.setSourceEvidence(node.getSourceEvidence());
        detail.setMetadata(node.getMetadata());
        detail.setCreatedAt(node.getCreatedAt());
        detail.setUpdatedAt(node.getUpdatedAt());

        // Get all related nodes
        List<NodeDetailDto.RelatedNodeDto> allRelated = new ArrayList<>();
        allRelated.addAll(getRelatedNodesForDetail(nodeId, "outgoing"));
        allRelated.addAll(getRelatedNodesForDetail(nodeId, "incoming"));
        detail.setAllRelated(allRelated);

        // Group by type
        detail.setRequirements(filterByType(allRelated, "REQUIREMENT"));
        detail.setScreens(filterByType(allRelated, "SCREEN"));
        detail.setJiraTasks(filterByType(allRelated, "JIRA_TASK", "JIRA_STORY", "JIRA_BUG", "JIRA_EPIC"));
        detail.setApis(filterByType(allRelated, "API"));
        detail.setServices(filterByType(allRelated, "SERVICE"));
        detail.setDatabases(filterByType(allRelated, "DATABASE", "TABLE"));
        detail.setTests(filterByType(allRelated, "TEST_CASE"));

        return detail;
    }

    private List<NodeDetailDto.RelatedNodeDto> getRelatedNodesForDetail(String nodeId, String direction) {
        List<NodeDetailDto.RelatedNodeDto> related = new ArrayList<>();
        String cypher;
        if ("outgoing".equals(direction)) {
            cypher = """
                    MATCH (s:KnowledgeNode {id: $nodeId})-[r:RELATES]->(t:KnowledgeNode)
                    RETURN t.id AS id, t.businessId AS businessId, t.name AS name, t.type AS type,
                           r.relationshipType AS relType, r.trigger AS trigger,
                           r.confidence AS confidence, r.status AS status
                    """;
        } else {
            cypher = """
                    MATCH (t:KnowledgeNode)-[r:RELATES]->(s:KnowledgeNode {id: $nodeId})
                    RETURN t.id AS id, t.businessId AS businessId, t.name AS name, t.type AS type,
                           r.relationshipType AS relType, r.trigger AS trigger,
                           r.confidence AS confidence, r.status AS status
                    """;
        }

        try (Session session = neo4jDriver.session()) {
            var result = session.run(cypher, Values.parameters("nodeId", nodeId));
            while (result.hasNext()) {
                Record record = result.next();
                NodeDetailDto.RelatedNodeDto dto = new NodeDetailDto.RelatedNodeDto();
                dto.setId(record.get("id").asString());
                dto.setBusinessId(record.get("businessId").asString(null));
                dto.setName(record.get("name").asString(null));
                dto.setType(record.get("type").asString(null));
                dto.setRelationshipType(record.get("relType").asString(null));
                dto.setTrigger(record.get("trigger").asString(null));
                dto.setConfidence(record.get("confidence").asDouble(1.0));
                dto.setStatus(record.get("status").asString("AI_SUGGESTED"));
                related.add(dto);
            }
        }
        return related;
    }

    private List<NodeDetailDto.RelatedNodeDto> filterByType(
            List<NodeDetailDto.RelatedNodeDto> all, String... types) {
        Set<String> typeSet = Set.of(types);
        return all.stream().filter(n -> typeSet.contains(n.getType())).collect(Collectors.toList());
    }

    // ==================== Impact Analysis ====================

    /**
     * Find all nodes that would be affected if a given node changes.
     * Per spec Section 15: Impact Analysis.
     */
    public List<KnowledgeNode> getImpactedNodes(String nodeId) {
        return nodeRepository.findImpactedNodes(nodeId);
    }

    // ==================== Project Management ====================

    /** Create a new project node */
    public KnowledgeNode createProject(String name, String description) {
        KnowledgeNode project = new KnowledgeNode();
        project.setBusinessId("PROJ-" + UUID.randomUUID().toString().substring(0, 8));
        project.setType("PROJECT");
        project.setName(name);
        project.setDescription(description);
        project.setProjectId(project.getBusinessId());
        project.setConfidence(1.0);
        project.setStatus("FACT");
        return saveNode(project);
    }

    /** Get all projects */
    public List<KnowledgeNode> getAllProjects() {
        return nodeRepository.findByType("PROJECT");
    }

    /** Find nodes by type */
    public List<KnowledgeNode> findByType(String type) {
        return nodeRepository.findByType(type);
    }
}
