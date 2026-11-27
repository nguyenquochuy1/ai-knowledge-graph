package com.aikg.service.chat;

import com.aikg.model.node.KnowledgeNode;
import com.aikg.repository.KnowledgeNodeRepository;
import com.aikg.service.analysis.ImpactAnalysisService;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class GraphAiTools {

    private final KnowledgeNodeRepository repository;
    private final ImpactAnalysisService impactService;

    public GraphAiTools(KnowledgeNodeRepository repository, ImpactAnalysisService impactService) {
        this.repository = repository;
        this.impactService = impactService;
    }

    @Tool("Finds nodes in the project by their name or description. Use this when the user asks about a specific feature, requirement, or class.")
    public String findNodeByName(String projectId, String searchQuery) {
        List<KnowledgeNode> nodes = repository.searchByName(projectId, searchQuery);
        if (nodes.isEmpty()) return "No nodes found matching: " + searchQuery;
        return nodes.stream()
                .map(n -> n.getType() + " [" + n.getBusinessId() + "]: " + n.getName())
                .collect(Collectors.joining("\n"));
    }

    @Tool("Finds all impacted downstream nodes if a given node is modified or breaks. Use this when the user asks about the impact, blast radius, or consequences of changing something.")
    public String getImpactAnalysis(String nodeId) {
        List<KnowledgeNode> impacted = impactService.analyzeImpact(nodeId);
        if (impacted.isEmpty()) return "No downstream impacts found for node " + nodeId;
        return impacted.stream()
                .map(n -> n.getType() + " [" + n.getBusinessId() + "]: " + n.getName())
                .collect(Collectors.joining("\n"));
    }

    @Tool("Finds the details of a specific node given its ID.")
    public String getNodeDetails(String nodeId) {
        return repository.findById(nodeId)
                .map(n -> "Name: " + n.getName() + "\nDescription: " + n.getDescription() + "\nType: " + n.getType())
                .orElse("Node not found.");
    }
}
