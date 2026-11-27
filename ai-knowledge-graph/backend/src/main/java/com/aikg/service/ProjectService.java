package com.aikg.service;

import com.aikg.model.entity.ProjectEntity;
import com.aikg.model.node.KnowledgeNode;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;
import com.aikg.repository.jpa.ProjectRepository;
import com.aikg.repository.jpa.DocumentRepository;
import com.aikg.repository.KnowledgeNodeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class ProjectService {

    private static final Logger log = LoggerFactory.getLogger(ProjectService.class);

    private final ProjectRepository projectRepository;
    private final KnowledgeNodeRepository nodeRepository;
    private final DocumentRepository documentRepository;
    private final Driver neo4jDriver;
    private final JdbcTemplate jdbcTemplate;

    @Value("${aikg.upload.directory:./uploads}")
    private String uploadDirectory;

    public ProjectService(ProjectRepository projectRepository, 
                          KnowledgeNodeRepository nodeRepository,
                          DocumentRepository documentRepository,
                          Driver neo4jDriver, 
                          JdbcTemplate jdbcTemplate) {
        this.projectRepository = projectRepository;
        this.nodeRepository = nodeRepository;
        this.documentRepository = documentRepository;
        this.neo4jDriver = neo4jDriver;
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ProjectEntity> getAllProjects() {
        return projectRepository.findAll();
    }

    public ProjectEntity createProject(String name, String description, String jiraHost, String jiraToken, String gitRepoUrl) {
        String id = "PROJ-" + UUID.randomUUID().toString().substring(0, 8);
        ProjectEntity project = new ProjectEntity(id, name, description);
        project.setJiraHost(jiraHost);
        project.setJiraToken(jiraToken);
        project.setGitRepoUrl(gitRepoUrl);
        project = projectRepository.save(project);
        
        // Also create a central PROJECT node in Neo4j so it appears in the Knowledge Graph
        KnowledgeNode projectNode = new KnowledgeNode();
        // Do not set id manually because it is @GeneratedValue
        projectNode.setBusinessId(id);
        projectNode.setProjectId(id);
        projectNode.setName(name);
        projectNode.setDescription(description);
        projectNode.setType("PROJECT");
        projectNode.setConfidence(1.0);
        projectNode.setStatus("FACT");
        nodeRepository.save(projectNode);
        
        return project;
    }

    public ProjectEntity updateProject(String projectId, String jiraHost, String jiraToken, String gitRepoUrl) {
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found"));
        
        project.setJiraHost(jiraHost);
        project.setJiraToken(jiraToken);
        project.setGitRepoUrl(gitRepoUrl);
        project.setUpdatedAt(java.time.LocalDateTime.now());
        
        return projectRepository.save(project);
    }

    public void deleteProject(String projectId) {
        // 1. Delete all nodes from Neo4j (GraphDB)
        try (Session session = neo4jDriver.session()) {
            session.run("MATCH (n:KnowledgeNode) WHERE n.projectId = $projectId DETACH DELETE n",
                    Values.parameters("projectId", projectId));
        } catch (Exception e) {
            log.error("Failed to delete project from GraphDB: {}", e.getMessage());
        }

        // 2. Delete all chunks from VectorDB
        try {
            jdbcTemplate.update("DELETE FROM document_chunks WHERE metadata->>'projectId' = ?", projectId);
        } catch (Exception e) {
            log.error("Failed to delete project from VectorDB: {}", e.getMessage());
        }

        // 3. Delete all documents from Postgres
        try {
            documentRepository.deleteAll(documentRepository.findByProjectId(projectId));
        } catch (Exception e) {
            log.error("Failed to delete project documents from Postgres: {}", e.getMessage());
        }

        // 4. Delete physical upload folder
        try {
            Path uploadPath = Path.of(uploadDirectory, projectId).toAbsolutePath();
            if (Files.exists(uploadPath)) {
                Files.walkFileTree(uploadPath, new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                        Files.delete(file);
                        return FileVisitResult.CONTINUE;
                    }
                    @Override
                    public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                        Files.delete(dir);
                        return FileVisitResult.CONTINUE;
                    }
                });
                log.info("Deleted upload folder for project {}", projectId);
            }
        } catch (IOException e) {
            log.warn("Could not delete upload folder for project {}: {}", projectId, e.getMessage());
        }

        // 5. Delete the project entity itself from Postgres
        projectRepository.deleteById(projectId);
    }
}

