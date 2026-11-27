package com.aikg.service.extraction;

import com.aikg.model.node.KnowledgeNode;
import com.aikg.model.relationship.SourceEvidence;
import com.aikg.service.parser.ChunkingService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatLanguageModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * AI-powered extractor that uses LLM to extract structured Screen,
 * Requirement, API, and other entities from document text.
 * 
 * Per spec Section 3: "AI phải extract thành structured data"
 */
@Service
public class EntityExtractor {

    private static final Logger log = LoggerFactory.getLogger(EntityExtractor.class);
    private final ChatLanguageModel chatModel;
    private final ObjectMapper objectMapper;

    public EntityExtractor(ChatLanguageModel chatModel) {
        this.chatModel = chatModel;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Extract all entities (screens, requirements, APIs, etc.) from a text chunk.
     */
    public List<KnowledgeNode> extractEntities(ChunkingService.TextChunk chunk, String projectId, String documentType, boolean generateTestCases) {
        String prompt = buildExtractionPrompt(chunk.text(), documentType, generateTestCases);
        
        try {
            String response = chatModel.generate(prompt);
            log.debug("Raw LLM response for chunk {}: {}", chunk.index(), response);
            List<KnowledgeNode> nodes = parseExtractionResponse(response, chunk, projectId);
            log.info("Extracted {} entities from chunk {} (page {})",
                    nodes.size(), chunk.index(), chunk.pageNumber());
            return nodes;
        } catch (Exception e) {
            log.error("Entity extraction failed for chunk {}: {}", chunk.index(), e.getMessage());
            return Collections.emptyList();
        }
    }

    private String buildExtractionPrompt(String text, String documentType, boolean generateTestCases) {
        String safeType = (documentType != null && !documentType.isEmpty()) ? documentType : "GENERAL";
        
        StringBuilder entityTypes = new StringBuilder();
        entityTypes.append("                - SCREEN: Any user interface screen, web page, mobile view, dialog, popup, modal, or dashboard. You MUST extract Popups, Modals, and Target Screens as independent SCREEN entities.\n");
        entityTypes.append("                - REQUIREMENT: Any business, functional, or non-functional requirement. Often expresses what the system must do, support, or comply with.\n");
        entityTypes.append("                - BUSINESS_RULE: Any logical rule, validation constraint, state transition condition, or calculation logic that governs business behavior.\n");
        entityTypes.append("                - API: Any REST/GraphQL endpoint, webhook, or external interface definition. Consolidate API details into a single entity per logical endpoint.\n");
        entityTypes.append("                - SERVICE: Any backend processing logic, query (e.g. Fetching list, updating status), controller, background job, or system service.\n");
        entityTypes.append("                - DATABASE: The overarching database system or datastore (e.g., Postgres, MongoDB). CRITICAL RULE: NEVER extract a data retrieval query or data processing step (e.g., 'Get uncompleted tasks') as a DATABASE! Such actions MUST be a SERVICE or API.\n");
        entityTypes.append("                - TABLE: Specific database tables, collections, or data models. CRITICAL RULE: NEVER extract a query or list view as a TABLE.\n");
        entityTypes.append("                - JIRA_TASK: Project management tasks, tickets, bugs, or epics mentioned in the text.\n");
        entityTypes.append("                - ACTION: User interactions, gestures, UI events, hardware triggers (e.g., clicking a button, submitting a form, swiping left/right, dragging, long press). You MUST extract gestures and hidden UI triggers as independent ACTION entities.\n");
        
        if ("TEST_SPEC".equals(safeType) || "GENERAL".equals(safeType) || generateTestCases) {
            entityTypes.append("                - TEST_CASE: Test scenarios, verification steps, or QA scripts.\n");
        }
        
        String negativeRules = "";
        if (generateTestCases) {
            negativeRules = "IMPORTANT (TEST CASE GENERATION ENABLED):\n" +
                    "Because generateTestCases=true, YOU MUST ALSO SYNTHESIZE AND GENERATE comprehensive TEST_CASE entities based on the document's content:\n" +
                    "1. UI/Validation Tests: Derived from constraints, input limits, or form validation rules.\n" +
                    "2. Functional Tests: Derived from user ACTIONs, business workflows, and event processing.\n" +
                    "3. Backend/DB Tests: Derived from SERVICE logic, API behaviors, or data persistence.\n" +
                    "Assign generated businessIds prefixed with \"TC_GEN_\" (e.g., \"TC_GEN_LOGIN_BTN_CLICK\", \"TC_GEN_EMAIL_FORMAT\").\n" +
                    "CRITICAL RULE: Generating TEST_CASE entities DOES NOT REPLACE the extraction of the actual ACTION, SERVICE, or BUSINESS_RULE entities! You MUST extract both the base structural entity AND the generated TEST_CASE.\n";
        } else if ("SCREEN_DESIGN".equals(safeType)) {
            negativeRules = "IMPORTANT: DO NOT extract TEST_CASE entities from UI validations or input checks. Extract them as BUSINESS_RULE instead.";
        } else if ("DATABASE_SCHEMA".equals(safeType)) {
            negativeRules = "IMPORTANT: Focus primarily on DATABASE and TABLE. Only extract other entities if explicitly referenced.";
        }

        return """
                You are an expert systems analyst AI capable of reading diverse technical documentation formats (Requirements, Design Specs, Spreadsheets, unstructured text) across multiple languages (English, Japanese, Vietnamese).
                You do not rely on rigid prefixes (like SCR-, REQ-). Instead, you infer the architectural or business meaning of the text to extract structured entities.
                
                Document Type Context: This document is categorized as %s.
                %s
                
                Analyze the following document text and extract ALL entities you find regardless of language or formatting style.
                Entity types to extract:
%s
                
                For each entity, provide:
                - businessId: The exact ID if explicitly defined in the text (e.g., "SCR-004", "REQ-023", "TC-01"). 
                  For APIs, use the Endpoint URL as the businessId. 
                  For TABLE and DATABASE, use the actual table/database name as the businessId.
                  If absolutely no explicit ID is found, you MUST generate a semantic ID based on the English translation of the entity's core name (e.g., "REQ_USER_LOGIN", "SERVICE_PAYMENT"). 
                  DO NOT generate generic sequential IDs like "API-01", "SCREEN_1", "REQ_1". Use descriptive semantic IDs to prevent data duplication across chunks!
                - type: One of the types defined above.
                - name: A descriptive name in Vietnamese.
                - nameEn: A descriptive name translated to English.
                - nameJa: A descriptive name translated to Japanese.
                - description: Brief description in Vietnamese.
                - descriptionEn: Brief description translated to English.
                - descriptionJa: Brief description translated to Japanese.
                
                Return ONLY a JSON array. No explanation text.
                Example:
                [
                  {
                    "businessId": "SCR-004",
                    "type": "SCREEN",
                    "name": "Màn hình chi tiết sản phẩm",
                    "nameEn": "Product Detail Screen",
                    "nameJa": "商品詳細画面",
                    "description": "Hiển thị tên sản phẩm, giá và số lượng",
                    "descriptionEn": "Displays product name, price, and quantity",
                    "descriptionJa": "商品名、価格、数量を表示する"
                  }
                ]
                
                If no entities are found, return an empty array: []
                
                Document text:
                ---
                %s
                ---
                """.formatted(safeType, negativeRules, entityTypes.toString(), text);
    }

    private List<KnowledgeNode> parseExtractionResponse(
            String response, ChunkingService.TextChunk chunk, String projectId) {
        List<KnowledgeNode> nodes = new ArrayList<>();

        try {
            // Clean response — extract JSON array between '[' and ']'
            String json = response.trim();
            int startIdx = json.indexOf('[');
            int endIdx = json.lastIndexOf(']');
            if (startIdx != -1 && endIdx > startIdx) {
                json = json.substring(startIdx, endIdx + 1);
            }

            JsonNode arrayNode = objectMapper.readTree(json);
            if (!arrayNode.isArray()) {
                log.warn("LLM response is not a JSON array");
                return nodes;
            }

            for (JsonNode item : arrayNode) {
                KnowledgeNode node = new KnowledgeNode();
                node.setBusinessId(getTextOrNull(item, "businessId"));
                node.setType(getTextOrNull(item, "type"));
                node.setName(getTextOrNull(item, "name"));
                node.setNameEn(getTextOrNull(item, "nameEn"));
                node.setNameJa(getTextOrNull(item, "nameJa"));
                node.setDescription(getTextOrNull(item, "description"));
                node.setDescriptionEn(getTextOrNull(item, "descriptionEn"));
                node.setDescriptionJa(getTextOrNull(item, "descriptionJa"));
                node.setProjectId(projectId);
                node.setConfidence(0.85); // Default AI extraction confidence
                node.setStatus("AI_SUGGESTED");

                // Source evidence
                SourceEvidence evidence = SourceEvidence.fromDocument(
                        chunk.documentName(), chunk.pageNumber(), null);
                evidence.setTextReference(truncateText(chunk.text(), 200));
                node.setSourceEvidence(evidence);



                nodes.add(node);
            }
        } catch (Exception e) {
            log.error("Failed to parse LLM extraction response: {}", e.getMessage());
            log.debug("Raw LLM response: {}", response);
        }

        return nodes;
    }

    private String getTextOrNull(JsonNode node, String field) {
        return node.has(field) && !node.get(field).isNull()
                ? node.get(field).asText() : null;
    }

    private String truncateText(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) return text;
        return text.substring(0, maxLength) + "...";
    }
}
