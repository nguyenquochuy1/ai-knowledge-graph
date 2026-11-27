package com.aikg.service.extraction;

import com.aikg.model.entity.DocumentEntity;
import com.aikg.model.node.KnowledgeNode;
import com.aikg.repository.jpa.DocumentRepository;
import com.aikg.service.graph.GraphService;
import com.aikg.service.parser.ChunkingService;
import com.aikg.service.parser.DocumentParserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.io.File;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;

/**
 * Orchestrates the full extraction pipeline:
 * Document → Parse → Chunk → Extract Entities → Extract Relationships → Store in Graph
 * 
 * Per spec Section 2.2 (Processing flow) and Section 29 (SSE for progress)
 */
@Service
public class ExtractionOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(ExtractionOrchestrator.class);

    private final DocumentParserService parserService;
    private final ChunkingService chunkingService;
    private final EntityExtractor entityExtractor;
    private final RelationshipExtractor relationshipExtractor;
    private final GraphService graphService;
    private final DocumentRepository documentRepository;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    public ExtractionOrchestrator(
            DocumentParserService parserService,
            ChunkingService chunkingService,
            EntityExtractor entityExtractor,
            RelationshipExtractor relationshipExtractor,
            GraphService graphService,
            DocumentRepository documentRepository,
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore) {
        this.parserService = parserService;
        this.chunkingService = chunkingService;
        this.entityExtractor = entityExtractor;
        this.relationshipExtractor = relationshipExtractor;
        this.graphService = graphService;
        this.documentRepository = documentRepository;
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
    }

    /**
     * Full pipeline: parse document → extract → store.
     * Sends progress updates via SSE.
     */
    public ExtractionResult processDocument(
            File file, String filename, String projectId, String documentType, boolean generateTestCases, SseEmitter emitter) {

        ExtractionResult result = new ExtractionResult();
        String documentId = null;

        try {
            // Step 1: Create Postgres DocumentEntity FIRST
            documentId = "DOC-" + UUID.randomUUID().toString().substring(0, 8);
            
            DocumentEntity docEntity = new DocumentEntity(
                    documentId,
                    projectId,
                    filename,
                    "uploads/" + projectId + "/" + filename
            );
            docEntity.setDocumentType(documentType);
            documentRepository.save(docEntity);

            // Step 1b: Parse document
            sendProgress(emitter, "PARSING", "Parsing document: " + filename);
            List<DocumentParserService.PageText> pages = parserService.parse(file, filename);
            result.totalPages = pages.size();
            sendProgress(emitter, "PARSED", "Parsed " + pages.size() + " pages");

            // Step 2: Create document node (reuses the same documentId from Step 1)
            KnowledgeNode docNode = new KnowledgeNode();
            docNode.setBusinessId(documentId);
            docNode.setType("DOCUMENT");
            docNode.setName(filename);
            docNode.setProjectId(projectId);
            docNode.setConfidence(1.0);
            docNode.setStatus("FACT");
            graphService.saveNode(docNode);
            result.documentNodeId = docNode.getId();

            // Step 2b: Fast-path for Schema Files (OpenAPI / SQL)
            String lowerFilename = filename.toLowerCase();
            if (lowerFilename.endsWith(".json") || lowerFilename.endsWith(".yaml") || lowerFilename.endsWith(".yml")) {
                sendProgress(emitter, "EXTRACTING", "Extracting OpenAPI schema...");
                List<KnowledgeNode> apiNodes = parserService.extractOpenApiNodes(file, projectId, documentId);
                
                sendProgress(emitter, "SAVING", "Saving " + apiNodes.size() + " API nodes...");
                for (KnowledgeNode node : apiNodes) {
                    node.setDocumentId(documentId);
                    graphService.saveNode(node);
                    graphService.createRelationship(node.getBusinessId(), documentId, "DEFINED_IN", null, 1.0, "FACT", projectId);
                }
                result.entitiesExtracted = apiNodes.size();
                
                sendProgress(emitter, "COMPLETED", "Completed schema extraction", 
                        Map.of("entitiesExtracted", result.entitiesExtracted, "relationshipsExtracted", 0, "totalPages", 0));
                
                documentRepository.findById(documentId).ifPresent(doc -> {
                    doc.setStatus("COMPLETED");
                    documentRepository.save(doc);
                });
                if (emitter != null) { try { emitter.complete(); } catch (Exception ignored) {} }
                return result;
            } else if (lowerFilename.endsWith(".sql")) {
                sendProgress(emitter, "EXTRACTING", "Extracting SQL schema...");
                List<KnowledgeNode> sqlNodes = parserService.extractSqlNodes(file, projectId, documentId);
                
                sendProgress(emitter, "SAVING", "Saving " + sqlNodes.size() + " DATABASE_TABLE nodes...");
                for (KnowledgeNode node : sqlNodes) {
                    node.setDocumentId(documentId);
                    graphService.saveNode(node);
                    graphService.createRelationship(node.getBusinessId(), documentId, "DEFINED_IN", null, 1.0, "FACT", projectId);
                }
                result.entitiesExtracted = sqlNodes.size();
                
                sendProgress(emitter, "COMPLETED", "Completed SQL schema extraction", 
                        Map.of("entitiesExtracted", result.entitiesExtracted, "relationshipsExtracted", 0, "totalPages", 0));
                
                documentRepository.findById(documentId).ifPresent(doc -> {
                    doc.setStatus("COMPLETED");
                    documentRepository.save(doc);
                });
                if (emitter != null) { try { emitter.complete(); } catch (Exception ignored) {} }
                return result;
            }

            // Step 3: Chunk text
            sendProgress(emitter, "CHUNKING", "Chunking text...");
            List<ChunkingService.TextChunk> chunks = chunkingService.chunkPages(pages, filename);
            result.totalChunks = chunks.size();
            sendProgress(emitter, "CHUNKED", "Created " + chunks.size() + " chunks");

            // Step 3b: Save chunks to Vector DB
            sendProgress(emitter, "VECTORIZING", "Saving chunks to Vector DB...");
            for (ChunkingService.TextChunk chunk : chunks) {
                Metadata metadata = new Metadata();
                metadata.put("projectId", projectId);
                metadata.put("documentId", documentId);
                metadata.put("filename", filename);
                metadata.put("pageNumber", String.valueOf(chunk.pageNumber()));
                
                TextSegment segment = TextSegment.from(chunk.text(), metadata);
                Embedding embedding = embeddingModel.embed(segment).content();
                embeddingStore.add(embedding, segment);
            }

            // Step 4: Extract entities from each chunk
            sendProgress(emitter, "EXTRACTING", "Extracting entities...");
            List<KnowledgeNode> allEntities = new ArrayList<>();
            for (int i = 0; i < chunks.size(); i++) {
                ChunkingService.TextChunk chunk = chunks.get(i);
                sendProgress(emitter, "EXTRACTING", "Extracting entities from chunk " + (i + 1) + "/" + chunks.size());
                List<KnowledgeNode> entities = entityExtractor.extractEntities(chunk, projectId, documentType, generateTestCases);
                for (KnowledgeNode entity : entities) {
                    entity.setDocumentId(documentId);
                }
                allEntities.addAll(entities);
            }

            // Step 5: Deduplicate entities by businessId
            sendProgress(emitter, "DEDUPLICATING", "Deduplicating entities...");
            Map<String, KnowledgeNode> uniqueEntities = new LinkedHashMap<>();
            for (KnowledgeNode entity : allEntities) {
                String key = entity.getBusinessId() + "_" + entity.getType();
                uniqueEntities.putIfAbsent(key, entity);
            }
            List<KnowledgeNode> deduplicated = new ArrayList<>(uniqueEntities.values());

            // Step 6: Save entities to graph and link to document
            sendProgress(emitter, "SAVING", "Saving " + deduplicated.size() + " entities...");
            for (KnowledgeNode entity : deduplicated) {
                if (entity.getBusinessId() == null || entity.getBusinessId().trim().isEmpty()) {
                    entity.setBusinessId("AI-GEN-" + UUID.randomUUID().toString().substring(0, 8));
                }
                graphService.saveNode(entity);
                // Link entity to source document for traceability
                graphService.createRelationship(
                        entity.getBusinessId(), documentId,
                        "DEFINED_IN", null,
                        1.0, "FACT", projectId);
            }
            result.entitiesExtracted = deduplicated.size();

            // Step 7: Extract relationships
            sendProgress(emitter, "MATCHING", "Extracting relationships...");
            List<RelationshipExtractor.ExtractedRelationship> allRels = new ArrayList<>();



            // From LLM (AI-powered)
            for (ChunkingService.TextChunk chunk : chunks) {
                List<RelationshipExtractor.ExtractedRelationship> rels =
                        relationshipExtractor.extractRelationships(deduplicated, chunk, projectId);
                allRels.addAll(rels);
            }

            // Step 8: Save relationships to graph
            sendProgress(emitter, "BUILDING", "Building graph relationships...");
            int relCount = 0;
            for (RelationshipExtractor.ExtractedRelationship rel : allRels) {
                boolean saved = graphService.createRelationship(
                        rel.sourceBusinessId, rel.targetBusinessId,
                        rel.relationshipType, rel.trigger,
                        rel.confidence, rel.status, projectId);
                if (saved) relCount++;
            }
            result.relationshipsExtracted = relCount;

            // Done
            sendProgress(emitter, "COMPLETED",
                    String.format("Completed! %d entities, %d relationships",
                            result.entitiesExtracted, result.relationshipsExtracted),
                    Map.of("entitiesExtracted", result.entitiesExtracted,
                           "relationshipsExtracted", result.relationshipsExtracted,
                           "totalPages", result.totalPages));

            // Update Postgres status
            documentRepository.findById(documentId).ifPresent(doc -> {
                doc.setStatus("COMPLETED");
                documentRepository.save(doc);
            });

            if (emitter != null) {
                try { emitter.complete(); } catch (Exception ignored) {}
            }

        } catch (Exception e) {
            log.error("Extraction pipeline failed: {}", e.getMessage(), e);
            result.error = e.getMessage();
            sendProgress(emitter, "ERROR", "Failed: " + e.getMessage(), null);
            
            if (documentId != null) {
                try {
                    // Update the Postgres status to FAILED if the entity was created
                    documentRepository.findById(documentId).ifPresent(doc -> {
                        doc.setStatus("FAILED");
                        documentRepository.save(doc);
                    });
                } catch (Exception dbEx) {
                    log.error("Failed to update document status", dbEx);
                }
            }

            if (emitter != null) {
                try { emitter.completeWithError(e); } catch (Exception ignored) {}
            }
        }

        return result;
    }

    /**
     * Process document asynchronously (non-blocking).
     */
    public void processDocumentAsync(
            File file, String filename, String projectId, String documentType, boolean generateTestCases, SseEmitter emitter) {
        
        Thread thread = new Thread(() -> {
            try {
                processDocument(file, filename, projectId, documentType, generateTestCases, emitter);
            } catch (Exception e) {
                log.error("Async extraction failed", e);
            }
        });
        thread.start();
    }

    private void sendProgress(SseEmitter emitter, String stage, String message) {
        sendProgress(emitter, stage, message, null);
    }

    private void sendProgress(SseEmitter emitter, String stage, String message, Map<String, Object> extraData) {
        log.info("[{}] {}", stage, message);
        if (emitter != null) {
            try {
                Map<String, Object> payload = new HashMap<>();
                payload.put("stage", stage);
                payload.put("message", message);
                if (extraData != null) {
                    payload.putAll(extraData);
                }
                String jsonPayload = objectMapper.writeValueAsString(payload);
                emitter.send(SseEmitter.event()
                        .name("progress")
                        .data(jsonPayload));
            } catch (Exception e) {
                log.warn("Failed to send SSE progress (client disconnected or timed out): {}", e.getMessage());
            }
        }
    }

    /**
     * Result of the extraction pipeline.
     */
    public static class ExtractionResult {
        public String documentNodeId;
        public int totalPages;
        public int totalChunks;
        public int entitiesExtracted;
        public int relationshipsExtracted;
        public String error;
    }
}
