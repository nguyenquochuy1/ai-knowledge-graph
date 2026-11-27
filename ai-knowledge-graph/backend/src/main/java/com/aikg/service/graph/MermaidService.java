package com.aikg.service.graph;

import com.aikg.model.dto.GraphDataDto;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Generates Mermaid diagram syntax from graph data.
 * Per spec Section 28: "Use Mermaid to render generated diagrams"
 */
@Service
public class MermaidService {

    private static final Map<String, String> TYPE_STYLES = Map.of(
            "SCREEN", "fill:#4FC3F7,stroke:#0288D1,color:#000",
            "REQUIREMENT", "fill:#81C784,stroke:#388E3C,color:#000",
            "API", "fill:#FFB74D,stroke:#F57C00,color:#000",
            "SERVICE", "fill:#CE93D8,stroke:#7B1FA2,color:#000",
            "TABLE", "fill:#A1887F,stroke:#5D4037,color:#fff",
            "DATABASE", "fill:#A1887F,stroke:#5D4037,color:#fff",
            "JIRA_TASK", "fill:#64B5F6,stroke:#1976D2,color:#000",
            "TEST_CASE", "fill:#E57373,stroke:#D32F2F,color:#fff",
            "DOCUMENT", "fill:#90A4AE,stroke:#455A64,color:#000"
    );

    /**
     * Generate Mermaid flowchart from graph data.
     */
    public String generateFlowchart(GraphDataDto graphData) {
        StringBuilder sb = new StringBuilder();
        sb.append("graph TD\n");

        // Node definitions
        Map<String, GraphDataDto.GraphNodeDto> nodeMap = new HashMap<>();
        for (GraphDataDto.GraphNodeDto node : graphData.getNodes()) {
            nodeMap.put(node.getId(), node);
            String shapeOpen = getShape(node.getType());
            String shapeClose = getShapeClose(shapeOpen);
            String label = sanitizeLabel(
                    node.getBusinessId() != null ? node.getBusinessId() + " " + node.getLabel() : node.getLabel());
            sb.append(String.format("    %s%s\"%s\"%s\n",
                    sanitizeId(node.getId()),
                    shapeOpen,
                    label,
                    shapeClose));
        }

        sb.append("\n");

        // Edges
        for (GraphDataDto.GraphEdgeDto edge : graphData.getEdges()) {
            String label = edge.getLabel() != null ? edge.getLabel() : "";
            if (edge.getTrigger() != null) {
                label = edge.getTrigger();
            }
            sb.append(String.format("    %s -->|%s| %s\n",
                    sanitizeId(edge.getFrom()),
                    sanitizeLabel(label),
                    sanitizeId(edge.getTo())));
        }

        // Styles
        sb.append("\n");
        Map<String, List<GraphDataDto.GraphNodeDto>> groups = graphData.getNodes().stream()
                .collect(Collectors.groupingBy(n -> n.getType() != null ? n.getType() : "UNKNOWN"));

        for (Map.Entry<String, List<GraphDataDto.GraphNodeDto>> entry : groups.entrySet()) {
            String style = TYPE_STYLES.getOrDefault(entry.getKey(), "fill:#E0E0E0,stroke:#9E9E9E");
            for (GraphDataDto.GraphNodeDto node : entry.getValue()) {
                sb.append(String.format("    style %s %s\n", sanitizeId(node.getId()), style));
            }
        }

        return sb.toString();
    }

    /**
     * Generate Mermaid for a specific screen flow.
     */
    public String generateScreenFlow(GraphDataDto graphData) {
        StringBuilder sb = new StringBuilder();
        sb.append("graph LR\n");

        for (GraphDataDto.GraphNodeDto node : graphData.getNodes()) {
            if ("SCREEN".equals(node.getType())) {
                String label = node.getBusinessId() + "\\n" + node.getLabel();
                sb.append(String.format("    %s[\"%s\"]\n", sanitizeId(node.getId()), label));
            }
        }

        for (GraphDataDto.GraphEdgeDto edge : graphData.getEdges()) {
            if ("NAVIGATES_TO".equals(edge.getRelationshipType())) {
                String label = edge.getTrigger() != null ? edge.getTrigger() : "NEXT";
                sb.append(String.format("    %s -->|%s| %s\n",
                        sanitizeId(edge.getFrom()), label, sanitizeId(edge.getTo())));
            }
        }

        return sb.toString();
    }

    private String getShape(String type) {
        return switch (type != null ? type : "") {
            case "SCREEN" -> "[";
            case "REQUIREMENT" -> "([";
            case "API" -> "{{";
            case "SERVICE" -> "((";
            case "TABLE", "DATABASE" -> "[(";
            default -> "[";
        };
    }

    private String getShapeClose(String shape) {
        return switch (shape) {
            case "[" -> "]";
            case "([" -> "])";
            case "{{" -> "}}";
            case "((" -> "))";
            case "[(" -> ")]";
            default -> "]";
        };
    }

    private String sanitizeId(String id) {
        if (id == null) return "unknown";
        return id.replaceAll("[^a-zA-Z0-9_]", "_");
    }

    private String sanitizeLabel(String label) {
        if (label == null) return "";
        return label.replace("\"", "'").replace("\n", " ");
    }
}
