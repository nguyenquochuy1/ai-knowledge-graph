package com.aikg.service.analysis;

import com.aikg.model.node.KnowledgeNode;
import com.aikg.repository.KnowledgeNodeRepository;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class CoverageService {

    private static final Set<String> JIRA_TYPES = Set.of(
            "JIRA_TASK", "JIRA_STORY", "JIRA_BUG", "JIRA_EPIC");

    private final KnowledgeNodeRepository repository;

    public CoverageService(KnowledgeNodeRepository repository) {
        this.repository = repository;
    }

    /**
     * Calculates the trace coverage between different node types.
     * e.g., How many Requirements have Jira Issues?
     */
    public Map<String, Object> getCoverageMetrics(String projectId) {
        Map<String, Object> metrics = new HashMap<>();

        List<KnowledgeNode> reqs = repository.findByProjectIdAndType(projectId, "REQUIREMENT");
        long totalReqs = reqs.size();
        
        long reqsWithJira = reqs.stream()
                .filter(req -> repository.findRelatedNodes(req.getId()).stream()
                        .anyMatch(n -> JIRA_TYPES.contains(n.getType())))
                .count();

        metrics.put("totalRequirements", totalReqs);
        metrics.put("requirementsWithJira", reqsWithJira);
        metrics.put("requirementJiraCoverage", totalReqs == 0 ? 0.0 : (double) reqsWithJira / totalReqs);

        // Collect all Jira nodes across all Jira types
        List<KnowledgeNode> jiras = new ArrayList<>();
        for (String jiraType : JIRA_TYPES) {
            jiras.addAll(repository.findByProjectIdAndType(projectId, jiraType));
        }
        long totalJiras = jiras.size();
        long jirasWithCode = jiras.stream()
                .filter(j -> repository.findNodesPointingTo(j.getId()).stream()
                        .anyMatch(n -> "GIT_COMMIT".equals(n.getType()) || "METHOD".equals(n.getType())))
                .count();

        metrics.put("totalJiraIssues", totalJiras);
        metrics.put("jiraWithCode", jirasWithCode);
        metrics.put("jiraCodeCoverage", totalJiras == 0 ? 0.0 : (double) jirasWithCode / totalJiras);

        return metrics;
    }
}

