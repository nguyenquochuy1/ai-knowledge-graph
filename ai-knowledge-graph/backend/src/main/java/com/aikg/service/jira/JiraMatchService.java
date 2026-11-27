package com.aikg.service.jira;

import com.aikg.model.jira.JiraIssue;
import com.aikg.model.jira.JiraMatchResult;
import com.aikg.model.node.KnowledgeNode;
import com.aikg.service.graph.GraphService;
import dev.langchain4j.model.chat.ChatLanguageModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import com.aikg.model.dto.GapDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.filter.Filter;
import static dev.langchain4j.store.embedding.filter.MetadataFilterBuilder.metadataKey;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.SystemMessage;

@Service
public class JiraMatchService {

    private static final Logger log = LoggerFactory.getLogger(JiraMatchService.class);

    private final GraphService graphService;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final JiraMatcherAi aiMatcher;

    interface JiraMatcherAi {
        @SystemMessage("You are an AI that matches software requirements to Jira issues. You must respond ONLY with a JSON object containing keys: 'jiraIssueKey' (the matched key or null), 'confidence' (0.0 to 1.0), and 'matchReason'.")
        @UserMessage("{{prompt}}")
        JiraMatchResult matchRequirement(@dev.langchain4j.service.V("prompt") String prompt);
    }

    @Autowired
    public JiraMatchService(ChatLanguageModel llm, GraphService graphService, 
                            EmbeddingModel embeddingModel, EmbeddingStore<TextSegment> embeddingStore) {
        this.graphService = graphService;
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.aiMatcher = AiServices.create(JiraMatcherAi.class, llm);
    }

    /**
     * Match each Requirement node against the provided Jira issues using the LLM.
     * Returns a list of match results (including low‑confidence matches).
     */
    public List<JiraMatchResult> matchRequirementsToJira(List<KnowledgeNode> requirements, List<JiraIssue> allIssues) {
        if (requirements.isEmpty() || allIssues.isEmpty()) return List.of();
        
        List<JiraMatchResult> results = new ArrayList<>();
        String projectId = requirements.get(0).getProjectId();

        for (KnowledgeNode req : requirements) {
            String reqText = req.getName() + "\n" + (req.getDescription() != null ? req.getDescription() : "");
            
            // 1. Vector Search to find top 3 candidates
            Embedding reqEmbedding = embeddingModel.embed(reqText).content();
            
            Filter projectFilter = metadataKey("projectId").isEqualTo(projectId)
                .and(metadataKey("type").isEqualTo("JIRA_ISSUE"));
                
            EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                .queryEmbedding(reqEmbedding)
                .maxResults(3)
                .minScore(0.5)
                .filter(projectFilter)
                .build();
                
            List<EmbeddingMatch<TextSegment>> matches = embeddingStore.search(searchRequest).matches();
            
            if (matches.isEmpty()) {
                log.info("No Jira candidates found for requirement: {}", req.getBusinessId());
                continue;
            }

            // Build a concise prompt for the LLM using ONLY the top candidates
            StringBuilder promptBuilder = new StringBuilder();
            promptBuilder.append("Requirement:\nTitle: ").append(req.getName()).append("\nDescription: ")
                         .append(req.getDescription() != null ? req.getDescription() : "").append("\n\n");
            promptBuilder.append("Candidate Jira issues:\n");
            for (EmbeddingMatch<TextSegment> match : matches) {
                promptBuilder.append(match.embedded().metadata().getString("jiraKey")).append(" - ")
                             .append(match.embedded().text()).append("\n");
            }
            promptBuilder.append("\nSelect the best matching Jira issue key from the candidates (or null if none match). Provide a confidence score (0.0 to 1.0) and a short reason.");

            // 2. LLM Reranking & Verification using Structured Output
            try {
                JiraMatchResult match = aiMatcher.matchRequirement(promptBuilder.toString());
                match.setRequirementBusinessId(req.getBusinessId());
                results.add(match);
                
                // Store match info as metadata on the requirement node
                req.getMetadata().put("jiraMatch", match);
                graphService.saveNode(req);
                log.info("Matched {} -> {} (Confidence: {})", req.getBusinessId(), match.getJiraIssueKey(), match.getConfidence());
            } catch (Exception e) {
                log.warn("Failed to match requirement {} using AI: {}", req.getBusinessId(), e.getMessage());
            }
        }
        return results;
    }

    // buildPrompt is removed since we build it inline now

    /** Detect gaps based on match confidence */
    public List<GapDto> detectGaps(List<JiraMatchResult> matches) {
        return matches.stream()
                .filter(m -> m.getConfidence() < 0.6)   // threshold – configurable
                .map(m -> {
                    GapDto g = new GapDto();
                    g.setType("LOW_CONFIDENCE_MATCH");
                    g.setReferenceId(m.getRequirementBusinessId());
                    g.setDescription("Requirement " + m.getRequirementBusinessId()
                            + " matches Jira " + m.getJiraIssueKey()
                            + " with low confidence (" + m.getConfidence() + ")");
                    g.setConfidence(m.getConfidence());
                    return g;
                })
                .collect(Collectors.toList());
    }
}
