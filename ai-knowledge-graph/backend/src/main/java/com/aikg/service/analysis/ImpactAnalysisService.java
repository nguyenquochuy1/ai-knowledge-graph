package com.aikg.service.analysis;

import com.aikg.model.node.KnowledgeNode;
import com.aikg.repository.KnowledgeNodeRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ImpactAnalysisService {

    private final KnowledgeNodeRepository repository;

    public ImpactAnalysisService(KnowledgeNodeRepository repository) {
        this.repository = repository;
    }

    /**
     * Determines all nodes downstream from a given node up to 5 levels deep.
     * Helpful for answering "If I change X, what else breaks?"
     */
    public List<KnowledgeNode> analyzeImpact(String nodeId) {
        return repository.findImpactedNodes(nodeId);
    }
}
