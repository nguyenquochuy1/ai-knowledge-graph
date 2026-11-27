package com.aikg.service.extraction;

import com.aikg.model.node.KnowledgeNode;
import com.aikg.model.relationship.SourceEvidence;
import com.aikg.service.parser.ChunkingService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatLanguageModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * AI-powered extractor for relationships between entities.
 * Uses LLM to discover connections based on document context.
 * 
 * Per spec Section 6: Relationship types (NAVIGATES_TO, IMPLEMENTS, CALLS, etc.)
 * Per spec Section 9: AI should suggest relationships with confidence scores
 */
@Service
public class RelationshipExtractor {

    private static final Logger log = LoggerFactory.getLogger(RelationshipExtractor.class);
    private final ChatLanguageModel chatModel;
    private final ObjectMapper objectMapper;

    public RelationshipExtractor(ChatLanguageModel chatModel) {
        this.chatModel = chatModel;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Extract relationships between a set of known entities based on document text.
     */
    public List<ExtractedRelationship> extractRelationships(
            List<KnowledgeNode> entities,
            ChunkingService.TextChunk chunk,
            String projectId) {
        
        if (entities.isEmpty()) return Collections.emptyList();

        String prompt = buildRelationshipPrompt(entities, chunk.text());

        try {
            String response = chatModel.generate(prompt);
            List<ExtractedRelationship> rels = parseRelationshipResponse(response, chunk);
            log.info("Extracted {} relationships from chunk {}", rels.size(), chunk.index());
            return rels;
        } catch (Exception e) {
            log.error("Relationship extraction failed: {}", e.getMessage());
            return Collections.emptyList();
        }
    }



    private String buildRelationshipPrompt(List<KnowledgeNode> entities, String text) {
        StringBuilder entityList = new StringBuilder();
        for (KnowledgeNode e : entities) {
            entityList.append(String.format("- %s [%s]: %s\n",
                    e.getBusinessId(), e.getType(), e.getName()));
        }

        return """
                You are an AI that extracts relationships between project entities (supports English, Japanese, Vietnamese, etc.).
                
                Known entities:
                """ + entityList + """
                
                Possible relationship types:
                - HAS_ACTION (Screen → Action: The screen contains this UI event or gesture)
                - NAVIGATES_TO (Action/Screen → Screen: Action triggers navigation to a new screen)
                - OPENS (Action → Screen: Action opens a Popup, Modal, or Dialog)
                - TRIGGERS (Action → API/Service: Action triggers a background process or API call)
                - IMPLEMENTS (Screen/Jira → Requirement)
                - CALLS (Screen/Service → API)
                - USES (Screen → Service)
                - READS (Service/API/Action → Table: Fetches or queries data from the table)
                - INSERTS (Service/API/Action → Table: Creates new records in the table)
                - UPDATES (Service/API/Action → Table: Modifies existing records in the table)
                - DELETES (Service/API/Action → Table: Removes records from the table)
                - VERIFIED_BY (Screen/Requirement/Action → TestCase)
                - DEFINED_IN (Requirement → Document)
                - IMPLEMENTED_BY (Requirement → Screen/API)
                - BELONGS_TO (Table → Database system)
                - RELATED_TO (generic, use only if no specific verb fits)
                - DEPENDS_ON (generic dependency)
                
                CRITICAL RULE: If a SERVICE or ACTION is responsible for querying or altering data, you MUST use the precise data-flow verbs: INSERTS, UPDATES, DELETES, or READS mapping to the respective TABLE. Do not use generic relationships for database logic!
                
                Analyze the document text in its original language (Japanese/English/etc.) and identify relationships between the entities listed above.
                For each relationship, provide a confidence score (0.0 to 1.0).
                
                Return ONLY a JSON array:
                [
                  {
                    "sourceBusinessId": "SCR-004",
                    "targetBusinessId": "REQ-023",
                    "relationshipType": "IMPLEMENTS",
                    "trigger": null,
                    "confidence": 0.92
                  }
                ]
                
                If no relationships found, return: []
                
                Document text:
                ---
                """ + text + """
                ---
                """;
    }

    private List<ExtractedRelationship> parseRelationshipResponse(
            String response, ChunkingService.TextChunk chunk) {
        List<ExtractedRelationship> relationships = new ArrayList<>();

        try {
            String json = response.trim();
            int startIdx = json.indexOf('[');
            int endIdx = json.lastIndexOf(']');
            if (startIdx != -1 && endIdx > startIdx) {
                json = json.substring(startIdx, endIdx + 1);
            }

            JsonNode arrayNode = objectMapper.readTree(json);
            if (!arrayNode.isArray()) return relationships;

            for (JsonNode item : arrayNode) {
                ExtractedRelationship rel = new ExtractedRelationship();
                rel.sourceBusinessId = getTextOrNull(item, "sourceBusinessId");
                rel.targetBusinessId = getTextOrNull(item, "targetBusinessId");
                rel.relationshipType = getTextOrNull(item, "relationshipType");
                rel.trigger = getTextOrNull(item, "trigger");
                rel.confidence = item.has("confidence") ? item.get("confidence").asDouble() : 0.7;
                rel.status = "AI_SUGGESTED";
                rel.sourceEvidence = SourceEvidence.fromDocument(
                        chunk.documentName(), chunk.pageNumber(), null);
                relationships.add(rel);
            }
        } catch (Exception e) {
            log.error("Failed to parse relationship response: {}", e.getMessage());
        }

        return relationships;
    }

    private String getTextOrNull(JsonNode node, String field) {
        return node.has(field) && !node.get(field).isNull()
                ? node.get(field).asText() : null;
    }

    /**
     * DTO for an extracted relationship before it's stored in Neo4j.
     */
    public static class ExtractedRelationship {
        public String sourceBusinessId;
        public String targetBusinessId;
        public String relationshipType;
        public String trigger;
        public double confidence;
        public String status;
        public SourceEvidence sourceEvidence;
    }
}
