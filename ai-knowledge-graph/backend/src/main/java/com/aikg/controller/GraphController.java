package com.aikg.controller;

import com.aikg.model.dto.GraphDataDto;
import com.aikg.model.dto.NodeDetailDto;
import com.aikg.model.node.KnowledgeNode;
import com.aikg.service.graph.GraphService;
import com.aikg.service.graph.MermaidService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for Knowledge Graph data and visualization.
 */
@RestController
@RequestMapping("/api/graph")
public class GraphController {

    private final GraphService graphService;
    private final MermaidService mermaidService;

    public GraphController(GraphService graphService, MermaidService mermaidService) {
        this.graphService = graphService;
        this.mermaidService = mermaidService;
    }

    /**
     * Get graph visualization data (nodes + edges).
     */
    @GetMapping("/{projectId}")
    public ResponseEntity<?> getGraph(
            @PathVariable String projectId,
            @RequestParam(required = false) List<String> types) {
        try {
            return ResponseEntity.ok(graphService.getGraphData(projectId, types));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("error", e.getClass().getName(), "message", e.getMessage() != null ? e.getMessage() : "null"));
        }
    }

    /**
     * Get node detail by ID.
     */
    @GetMapping("/node/{nodeId}")
    public ResponseEntity<NodeDetailDto> getNodeDetail(@PathVariable String nodeId) {
        return ResponseEntity.ok(graphService.getNodeDetail(nodeId));
    }

    /**
     * Update node status (verify/reject).
     */
    @PatchMapping("/node/{nodeId}/status")
    public ResponseEntity<KnowledgeNode> updateNodeStatus(
            @PathVariable String nodeId,
            @RequestBody Map<String, String> body) {
        String status = body.get("status");
        return ResponseEntity.ok(graphService.updateNodeStatus(nodeId, status));
    }

    /**
     * Update node name.
     */
    @PatchMapping("/node/{nodeId}/name")
    public ResponseEntity<KnowledgeNode> updateNodeName(
            @PathVariable String nodeId,
            @RequestBody Map<String, String> body) {
        String name = body.get("name");
        return ResponseEntity.ok(graphService.updateNodeName(nodeId, name));
    }

    /**
     * Update node description.
     */
    @PatchMapping("/node/{nodeId}/description")
    public ResponseEntity<KnowledgeNode> updateNodeDescription(
            @PathVariable String nodeId,
            @RequestBody Map<String, String> body) {
        String description = body.get("description");
        return ResponseEntity.ok(graphService.updateNodeDescription(nodeId, description));
    }

    /**
     * Delete a single node.
     */
    @DeleteMapping("/node/{nodeId}")
    public ResponseEntity<?> deleteNode(@PathVariable String nodeId) {
        graphService.deleteNode(nodeId);
        return ResponseEntity.ok(Map.of("message", "Node deleted"));
    }

    /**
     * Delete entire project graph.
     */
    @DeleteMapping("/{projectId}")
    public ResponseEntity<?> deleteGraph(@PathVariable String projectId) {
        graphService.deleteGraphByProjectId(projectId);
        return ResponseEntity.ok(Map.of("message", "Graph deleted"));
    }

    /**
     * Update an edge's relationship type.
     */
    @PatchMapping("/edge/{edgeId}")
    public ResponseEntity<?> updateEdge(
            @PathVariable String edgeId,
            @RequestBody Map<String, String> body) {
        String type = body.get("type");
        boolean updated = graphService.updateEdgeType(edgeId, type);
        if (updated) {
            return ResponseEntity.ok(Map.of("message", "Edge updated"));
        } else {
            return ResponseEntity.badRequest().body(Map.of("message", "Failed to update edge"));
        }
    }

    /**
     * Create a new edge.
     */
    @PostMapping("/edge")
    public ResponseEntity<?> createEdge(@RequestBody Map<String, String> body) {
        String sourceId = body.get("sourceId");
        String targetId = body.get("targetId");
        String type = body.get("type");
        boolean created = graphService.createRelationshipById(sourceId, targetId, type);
        if (created) {
            return ResponseEntity.ok(Map.of("message", "Edge created"));
        } else {
            return ResponseEntity.badRequest().body(Map.of("message", "Failed to create edge"));
        }
    }

    /**
     * Delete an edge.
     */
    @DeleteMapping("/edge/{edgeId}")
    public ResponseEntity<?> deleteEdge(@PathVariable String edgeId) {
        boolean deleted = graphService.deleteEdge(edgeId);
        if (deleted) {
            return ResponseEntity.ok(Map.of("message", "Edge deleted"));
        } else {
            return ResponseEntity.badRequest().body(Map.of("message", "Failed to delete edge"));
        }
    }

    /**
     * Search nodes by name.
     */
    @GetMapping("/{projectId}/search")
    public ResponseEntity<List<KnowledgeNode>> searchNodes(
            @PathVariable String projectId,
            @RequestParam String q) {
        return ResponseEntity.ok(graphService.searchNodes(projectId, q));
    }

    /**
     * Get Mermaid flowchart for the project.
     */
    @GetMapping("/{projectId}/mermaid")
    public ResponseEntity<Map<String, String>> getMermaid(
            @PathVariable String projectId,
            @RequestParam(defaultValue = "full") String view) {
        GraphDataDto graphData = graphService.getGraphData(projectId, null);
        String mermaid;
        if ("screen-flow".equals(view)) {
            mermaid = mermaidService.generateScreenFlow(graphData);
        } else {
            mermaid = mermaidService.generateFlowchart(graphData);
        }
        return ResponseEntity.ok(Map.of("mermaid", mermaid));
    }

    /**
     * Impact analysis — what is affected if a node changes.
     * Per spec Section 15.
     */
    @GetMapping("/impact/{nodeId}")
    public ResponseEntity<List<KnowledgeNode>> getImpact(@PathVariable String nodeId) {
        return ResponseEntity.ok(graphService.getImpactedNodes(nodeId));
    }
}
