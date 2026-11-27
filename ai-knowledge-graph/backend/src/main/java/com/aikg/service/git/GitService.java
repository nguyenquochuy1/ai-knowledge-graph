package com.aikg.service.git;

import com.aikg.model.node.KnowledgeNode;
import com.aikg.service.graph.GraphService;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.aikg.model.entity.ProjectEntity;
import com.aikg.repository.jpa.ProjectRepository;

@Service
public class GitService {
    private static final Logger log = LoggerFactory.getLogger(GitService.class);
    
    private final GraphService graphService;
    private final ProjectRepository projectRepository;
    
    // Regex to find Jira keys like PROJ-123
    private static final Pattern JIRA_KEY_PATTERN = Pattern.compile("([A-Z]+-\\d+)");

    public GitService(GraphService graphService, ProjectRepository projectRepository) {
        this.graphService = graphService;
        this.projectRepository = projectRepository;
    }

    /**
     * Clones or opens the local repository, reads the commit history, 
     * and saves each commit as a KnowledgeNode in Neo4j.
     */
    public void scanRepository(String projectId) {
        Optional<ProjectEntity> projOpt = projectRepository.findById(projectId);
        if (projOpt.isEmpty() || projOpt.get().getGitRepoUrl() == null || projOpt.get().getGitRepoUrl().isEmpty()) {
            log.warn("Git config missing for project {}", projectId);
            return;
        }
        String repoUrl = projOpt.get().getGitRepoUrl();
        File repoDir = new File(System.getProperty("java.io.tmpdir"), "repos/" + projectId);
        
        try (Git git = getOrCloneRepo(repoDir, repoUrl)) {
            // Limit to 100 most recent commits to prevent graph explosion
            Iterable<RevCommit> commits = git.log().setMaxCount(100).call();
            for (RevCommit commit : commits) {
                processCommit(commit, projectId);
            }
        } catch (Exception e) {
            log.error("Failed to scan git repository", e);
            throw new RuntimeException("Failed to scan git repository", e);
        }
    }

    private Git getOrCloneRepo(File repoDir, String repoUrl) throws Exception {
        if (repoDir.exists() && new File(repoDir, ".git").exists()) {
            log.info("Opening existing repository at {}", repoDir.getAbsolutePath());
            return Git.open(repoDir);
        } else {
            log.info("Cloning repository {} to {}", repoUrl, repoDir.getAbsolutePath());
            return Git.cloneRepository()
                    .setURI(repoUrl)
                    .setDirectory(repoDir)
                    .call();
        }
    }

    private void processCommit(RevCommit commit, String projectId) {
        String hash = commit.getName();
        String message = commit.getFullMessage();
        String author = commit.getAuthorIdent().getName();
        
        KnowledgeNode commitNode = new KnowledgeNode();
        commitNode.setBusinessId(hash.substring(0, 8)); // short hash
        commitNode.setType("GIT_COMMIT");
        commitNode.setName("Commit " + hash.substring(0, 8));
        commitNode.setDescription(message);
        commitNode.setProjectId(projectId);
        commitNode.addMetadata("hash", hash);
        commitNode.addMetadata("author", author);
        commitNode.addMetadata("timestamp", commit.getCommitTime());
        
        graphService.saveNode(commitNode);
        
        // Find Jira keys and link
        Matcher matcher = JIRA_KEY_PATTERN.matcher(message);
        while (matcher.find()) {
            String jiraKey = matcher.group(1);
            // In a full implementation, we'd check if the Jira node exists first
            graphService.createRelationship(
                commitNode.getBusinessId(), 
                jiraKey, 
                "IMPLEMENTS", 
                "Commit Message Mention", 
                1.0, 
                "FACT", 
                projectId
            );
        }
    }
}
