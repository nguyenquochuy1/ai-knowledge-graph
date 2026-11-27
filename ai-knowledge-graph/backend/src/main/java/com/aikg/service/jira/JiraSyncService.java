package com.aikg.service.jira;

import com.aikg.model.jira.JiraIssue;
import com.aikg.model.node.KnowledgeNode;
import com.aikg.service.graph.GraphService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.aikg.model.entity.ProjectEntity;
import com.aikg.repository.jpa.ProjectRepository;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;

@Service
public class JiraSyncService {

    private static final Logger log = LoggerFactory.getLogger(JiraSyncService.class);

    private final JiraApiClient jiraApiClient;
    private final GraphService graphService;
    private final JiraMatchService jiraMatchService;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final ProjectRepository projectRepository;

    public JiraSyncService(JiraApiClient jiraApiClient, GraphService graphService, 
                           JiraMatchService jiraMatchService,
                           EmbeddingModel embeddingModel, 
                           EmbeddingStore<TextSegment> embeddingStore,
                           ProjectRepository projectRepository) {
        this.jiraApiClient = jiraApiClient;
        this.graphService = graphService;
        this.jiraMatchService = jiraMatchService;
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.projectRepository = projectRepository;
    }

    /** Pull all Jira issues and upsert them as KnowledgeNode entries */
    public void syncAllIssues(String projectId) {
        Optional<ProjectEntity> projOpt = projectRepository.findById(projectId);
        if (projOpt.isEmpty() || projOpt.get().getJiraHost() == null || projOpt.get().getJiraToken() == null) {
            log.warn("Jira config missing for project {}", projectId);
            return;
        }
        ProjectEntity project = projOpt.get();

        // Simple JQL to fetch all issues the token can see
        Flux<JiraIssue> issues = jiraApiClient.getIssues("order by created DESC", project.getJiraHost(), project.getJiraToken());
        issues.collectList().subscribe(issueList -> {
            issueList.forEach(issue -> upsertIssue(issue, projectId));
            // Run matching after sync — scoped to project
            jiraMatchService.matchRequirementsToJira(
                    graphService.findByProjectAndType(projectId, "REQUIREMENT"), issueList);
        });
    }

    /** Helper for retrieving matches on demand */
    public List<com.aikg.model.jira.JiraMatchResult> fetchLatestIssuesAndMatch(String projectId) {
        try {
            Optional<ProjectEntity> projOpt = projectRepository.findById(projectId);
            if (projOpt.isEmpty() || projOpt.get().getJiraHost() == null || projOpt.get().getJiraToken() == null) {
                log.warn("Jira config missing for project {}", projectId);
                return List.of();
            }
            ProjectEntity project = projOpt.get();

            List<JiraIssue> issues = jiraApiClient.getIssues("order by created DESC", project.getJiraHost(), project.getJiraToken()).collectList().block();
            if (issues == null) return List.of();
            return jiraMatchService.matchRequirementsToJira(
                    graphService.findByProjectAndType(projectId, "REQUIREMENT"), issues);
        } catch (Exception e) {
            log.warn("Jira fetch/match failed: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * Process an incoming Jira webhook payload and sync the issue to the knowledge graph.
     */
    @SuppressWarnings("unchecked")
    public void processWebhookEvent(Map<String, Object> payload, String projectId) {
        try {
            if (payload.containsKey("issue")) {
                Map<String, Object> issueMap = (Map<String, Object>) payload.get("issue");
                String key = (String) issueMap.get("key");
                Map<String, Object> fields = (Map<String, Object>) issueMap.get("fields");
                
                JiraIssue issue = new JiraIssue();
                issue.setKey(key);
                
                if (fields != null) {
                    issue.setSummary((String) fields.get("summary"));
                    issue.setDescription((String) fields.get("description"));
                    
                    Map<String, Object> issuetype = (Map<String, Object>) fields.get("issuetype");
                    if (issuetype != null) {
                        issue.setIssueType((String) issuetype.get("name"));
                    }
                    
                    Map<String, Object> status = (Map<String, Object>) fields.get("status");
                    if (status != null) {
                        issue.setStatus((String) status.get("name"));
                    }
                    
                    Map<String, Object> priority = (Map<String, Object>) fields.get("priority");
                    if (priority != null) {
                        issue.setPriority((String) priority.get("name"));
                    }
                    
                    Map<String, Object> assignee = (Map<String, Object>) fields.get("assignee");
                    if (assignee != null) {
                        issue.setAssignee((String) assignee.get("displayName"));
                    }
                }
                
                log.info("Received Jira Webhook for issue: {}", key);
                upsertIssue(issue, projectId);
                
                // Run automatic matching for this specific issue
                jiraMatchService.matchRequirementsToJira(
                        graphService.findByProjectAndType(projectId, "REQUIREMENT"), List.of(issue));
            }
        } catch (Exception e) {
            log.warn("Failed to process webhook event: {}", e.getMessage());
        }
    }


    private void upsertIssue(JiraIssue jiraIssue, String projectId) {
        KnowledgeNode node = new KnowledgeNode();
        node.setBusinessId(jiraIssue.getKey());
        node.setType(mapIssueType(jiraIssue.getIssueType()));
        node.setName(jiraIssue.getSummary());
        node.setDescription(jiraIssue.getDescription());
        node.setProjectId(projectId);
        node.setSourceJiraKey(jiraIssue.getKey());
        node.setConfidence(1.0);
        node.setStatus("FACT");

        // Store additional Jira metadata
        if (jiraIssue.getStatus() != null) {
            node.addMetadata("jiraStatus", jiraIssue.getStatus());
        }
        if (jiraIssue.getPriority() != null) {
            node.addMetadata("jiraPriority", jiraIssue.getPriority());
        }
        if (jiraIssue.getAssignee() != null) {
            node.addMetadata("assignee", jiraIssue.getAssignee());
        }

        graphService.saveNode(node);

        // Store in Vector DB for fast matching
        try {
            String contentToEmbed = jiraIssue.getKey() + " - " + jiraIssue.getSummary() + "\n" + 
                                    (jiraIssue.getDescription() != null ? jiraIssue.getDescription() : "");
            Metadata metadata = new Metadata();
            metadata.put("projectId", projectId);
            metadata.put("type", "JIRA_ISSUE");
            metadata.put("jiraKey", jiraIssue.getKey());
            
            TextSegment segment = TextSegment.from(contentToEmbed, metadata);
            Embedding embedding = embeddingModel.embed(segment).content();
            embeddingStore.add(embedding, segment);
        } catch (Exception e) {
            log.warn("Failed to embed Jira issue {}: {}", jiraIssue.getKey(), e.getMessage());
        }
    }

    /**
     * Maps Jira issue type string to the NodeType enum values.
     * Falls back to JIRA_TASK for unknown types.
     */
    private String mapIssueType(String issueType) {
        if (issueType == null) return "JIRA_TASK";
        return switch (issueType.toLowerCase()) {
            case "epic" -> "JIRA_EPIC";
            case "story", "user story" -> "JIRA_STORY";
            case "bug" -> "JIRA_BUG";
            default -> "JIRA_TASK";
        };
    }
}
