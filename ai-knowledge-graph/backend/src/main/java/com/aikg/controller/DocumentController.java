package com.aikg.controller;

import com.aikg.service.extraction.ExtractionOrchestrator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.List;
import com.aikg.model.entity.DocumentEntity;
import com.aikg.repository.jpa.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import com.aikg.service.graph.GraphService;
import java.util.Optional;

/**
 * REST API for document upload and processing.
 * Supports SSE for real-time progress tracking.
 * Per spec Section 29: SSE for long-running operations.
 */
@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private static final Logger log = LoggerFactory.getLogger(DocumentController.class);

    private final ExtractionOrchestrator orchestrator;
    private final DocumentRepository documentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final GraphService graphService;

    @Value("${aikg.upload.directory:./uploads}")
    private String uploadDirectory;

    public DocumentController(ExtractionOrchestrator orchestrator, 
                              DocumentRepository documentRepository,
                              JdbcTemplate jdbcTemplate,
                              GraphService graphService) {
        this.orchestrator = orchestrator;
        this.documentRepository = documentRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.graphService = graphService;
    }

    /**
     * Upload and process a document — returns SSE stream of progress.
     */
    @PostMapping(value = "/upload", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam("projectId") String projectId,
            @RequestParam(value = "documentType", required = false) String documentType,
            @RequestParam(value = "generateTestCases", required = false, defaultValue = "false") boolean generateTestCases) {

        SseEmitter emitter = new SseEmitter(7_200_000L); // 2 hours timeout for long LLM extraction

        // Save file to disk
        File savedFile = null;
        try {
            Path uploadPath = Path.of(uploadDirectory, projectId).toAbsolutePath();
            Files.createDirectories(uploadPath);
            savedFile = uploadPath.resolve(file.getOriginalFilename()).toFile();
            file.transferTo(savedFile);
        } catch (IOException e) {
            log.error("Failed to save uploaded file: {}", e.getMessage(), e);
            emitter.completeWithError(e);
            return emitter;
        }

        // Process async with SSE progress
        orchestrator.processDocumentAsync(savedFile, file.getOriginalFilename(), projectId, documentType, generateTestCases, emitter);

        return emitter;
    }

    /**
     * Upload and process — simple JSON response (non-SSE).
     */
    @PostMapping("/upload-sync")
    public ResponseEntity<?> uploadDocumentSync(
            @RequestParam("file") MultipartFile file,
            @RequestParam("projectId") String projectId,
            @RequestParam(value = "documentType", required = false) String documentType,
            @RequestParam(value = "generateTestCases", required = false, defaultValue = "false") boolean generateTestCases) {

        // Save file
        File savedFile = null;
        try {
            Path uploadPath = Path.of(uploadDirectory, projectId).toAbsolutePath();
            Files.createDirectories(uploadPath);
            savedFile = uploadPath.resolve(file.getOriginalFilename()).toFile();
            file.transferTo(savedFile);
        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Failed to save file: " + e.getMessage()));
        }

        ExtractionOrchestrator.ExtractionResult result =
                orchestrator.processDocument(savedFile, file.getOriginalFilename(), projectId, documentType, generateTestCases, null);

        if (result.error != null) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", result.error));
        }

        return ResponseEntity.ok(Map.of(
                "documentNodeId", result.documentNodeId,
                "entitiesExtracted", result.entitiesExtracted,
                "relationshipsExtracted", result.relationshipsExtracted,
                "totalPages", result.totalPages
        ));
    }

    /**
     * Get all documents for a project from PostgreSQL.
     */
    @GetMapping("/project/{projectId}")
    public ResponseEntity<List<DocumentEntity>> getProjectDocuments(@PathVariable String projectId) {
        return ResponseEntity.ok(documentRepository.findByProjectId(projectId));
    }

    /**
     * Delete a document completely (Postgres, GraphDB, VectorDB, File).
     */
    @DeleteMapping("/{projectId}/{documentId}")
    public ResponseEntity<?> deleteDocument(@PathVariable String projectId, @PathVariable String documentId) {
        Optional<DocumentEntity> docOpt = documentRepository.findById(documentId);
        if (docOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        DocumentEntity doc = docOpt.get();

        // 1. Delete from Neo4j
        try {
            graphService.deleteDocumentNodes(documentId);
        } catch (Exception e) {
            log.error("Failed to delete document from GraphDB", e);
        }

        // 2. Delete from VectorDB
        try {
            jdbcTemplate.update("DELETE FROM document_chunks WHERE metadata->>'documentId' = ?", documentId);
        } catch (Exception e) {
            log.error("Failed to delete document from VectorDB", e);
        }

        // 3. Delete physical file
        try {
            Path filePath = Path.of(uploadDirectory, projectId, doc.getFilename());
            Files.deleteIfExists(filePath);
        } catch (IOException e) {
            log.warn("Could not delete physical file: {}", e.getMessage());
        }

        // 4. Delete from Postgres
        documentRepository.deleteById(documentId);

        return ResponseEntity.ok(Map.of("message", "Document deleted successfully"));
    }
}
