package com.aikg.service.analysis;

import com.aikg.model.dto.GapDto;
import com.aikg.model.node.KnowledgeNode;
import com.aikg.repository.KnowledgeNodeRepository;
import dev.langchain4j.model.chat.ChatLanguageModel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ConflictDetectionService {

    private final KnowledgeNodeRepository repository;
    private final ChatLanguageModel llm;

    public ConflictDetectionService(KnowledgeNodeRepository repository, ChatLanguageModel llm) {
        this.repository = repository;
        this.llm = llm;
    }

    /**
     * Finds potential conflicts between Requirements using the LLM.
     */
    public List<GapDto> detectConflicts(String projectId) {
        List<GapDto> conflicts = new ArrayList<>();
        List<KnowledgeNode> reqs = repository.findByProjectIdAndType(projectId, "REQUIREMENT");

        // Simple O(N^2) comparison for MVP (ideally use embeddings/vector search to find similar ones first)
        for (int i = 0; i < reqs.size(); i++) {
            for (int j = i + 1; j < reqs.size(); j++) {
                KnowledgeNode r1 = reqs.get(i);
                KnowledgeNode r2 = reqs.get(j);

                String prompt = String.format(
                        "Analyze the following two software requirements for any logical conflicts or contradictions.\n\n" +
                        "Requirement 1 (%s):\nTitle: %s\nDesc: %s\n\n" +
                        "Requirement 2 (%s):\nTitle: %s\nDesc: %s\n\n" +
                        "Do they conflict? Reply with YES or NO, followed by a comma, and a short 1-sentence reason.",
                        r1.getBusinessId(), r1.getName(), r1.getDescription(),
                        r2.getBusinessId(), r2.getName(), r2.getDescription()
                );

                String response = llm.generate(prompt);
                if (response.trim().toUpperCase().startsWith("YES")) {
                    String[] parts = response.split(",", 2);
                    String reason = parts.length > 1 ? parts[1].trim() : "Conflict detected by AI";
                    
                    GapDto conflict = new GapDto();
                    conflict.setType("CONFLICT");
                    conflict.setReferenceId(r1.getBusinessId() + " vs " + r2.getBusinessId());
                    conflict.setDescription(reason);
                    conflict.setConfidence(0.9); // High confidence flag
                    conflicts.add(conflict);
                }
            }
        }
        return conflicts;
    }
}
