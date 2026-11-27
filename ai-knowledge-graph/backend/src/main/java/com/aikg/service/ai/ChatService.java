package com.aikg.service.ai;

import com.aikg.model.dto.GraphDataDto;
import com.aikg.model.node.KnowledgeNode;
import com.aikg.service.graph.GraphService;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.service.UserMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import com.aikg.service.chat.GraphAiTools;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingMatch;

/**
 * AI Chat service — answers questions about the project knowledge graph.
 * Per spec Section 17.4: AI Chat.
 * 
 * Uses graph context to provide answers with references.
 * 
 * Language matching strategy: Qwen 2.5:7b ignores @SystemMessage when context
 * contains Chinese/Japanese text. The only reliable approach is to detect the
 * user's language and inject a strong instruction IN THAT LANGUAGE directly
 * into the user message prompt.
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final GraphAiTools graphAiTools;
    private final ProjectAssistant assistant;
    private final ChatLanguageModel chatModel;
    private final GraphService graphService;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;

    /**
     * Language-specific instructions map.
     * Each entry contains a strong instruction telling the model to respond
     * ONLY in that language, written IN that language for maximum effectiveness.
     */
    private static final Map<String, String> LANGUAGE_INSTRUCTIONS = new LinkedHashMap<>();
    static {
        LANGUAGE_INSTRUCTIONS.put("vi",
                "BẮT BUỘC: Toàn bộ câu trả lời của bạn (giải thích, kết luận, câu hỏi thêm) " +
                "PHẢI viết 100% bằng Tiếng Việt. TUYỆT ĐỐI KHÔNG được viết bất kỳ câu nào bằng tiếng Trung " +
                "(không viết \"目前没有...\", \"如果您需要...\", \"请问...\"). " +
                "Nếu tên node chứa chữ Hán/Nhật thì giữ nguyên tên đó, nhưng toàn bộ văn bản giải thích xung quanh BẮT BUỘC là Tiếng Việt.");
        LANGUAGE_INSTRUCTIONS.put("ja",
                "必須ルール：回答全体（説明、結論、追加質問）を100%日本語で記述してください。" +
                "中国語の文（「目前没有...」「如果您需要...」「请问...」など）は絶対に使用しないでください。" +
                "ノード名に漢字が含まれていてもそのまま保持し、周囲の説明文は必ず日本語で記述してください。");
        LANGUAGE_INSTRUCTIONS.put("en",
                "MANDATORY: Your ENTIRE response (explanations, conclusions, follow-up questions) " +
                "MUST be written 100% in English. ABSOLUTELY DO NOT write any sentence in Chinese " +
                "(do not write \"目前没有...\", \"如果您需要...\", \"请问...\"). " +
                "If node names contain Chinese/Japanese characters, keep those names as-is but ALL surrounding text MUST be in English.");
        LANGUAGE_INSTRUCTIONS.put("ko",
                "필수 규칙: 전체 답변(설명, 결론, 추가 질문)을 100% 한국어로 작성해야 합니다. " +
                "중국어 문장(\"目前没有...\", \"如果您需要...\", \"请问...\" 등)은 절대 사용하지 마세요. " +
                "노드 이름에 한자가 포함되어 있으면 그대로 유지하되, 주변 설명 텍스트는 반드시 한국어로 작성하세요.");
        LANGUAGE_INSTRUCTIONS.put("fr",
                "OBLIGATOIRE : Toute votre réponse (explications, conclusions, questions complémentaires) " +
                "DOIT être rédigée à 100% en français. N'écrivez JAMAIS de phrases en chinois.");
        LANGUAGE_INSTRUCTIONS.put("zh",
                "请用中文回答所有问题。");
    }

    interface ProjectAssistant {
        String chat(@MemoryId String memoryId, @UserMessage String userMessage);
    }

    public ChatService(ChatLanguageModel chatModel, GraphService graphService, GraphAiTools graphAiTools,
                       EmbeddingModel embeddingModel, EmbeddingStore<TextSegment> embeddingStore) {
        this.chatModel = chatModel;
        this.graphService = graphService;
        this.graphAiTools = graphAiTools;
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        
        this.assistant = dev.langchain4j.service.AiServices.builder(ProjectAssistant.class)
                .chatLanguageModel(chatModel)
                .tools(graphAiTools)
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.withMaxMessages(10))
                .build();
    }

    /**
     * Process a user question about the project.
     */
    public ChatResponse ask(String question, String projectId) {
        try {
            // Build context from the knowledge graph
            String graphContext = buildGraphContext(projectId);

            // Detect user language and get language-specific instruction
            String detectedLang = detectLanguage(question);
            String langInstruction = LANGUAGE_INSTRUCTIONS.getOrDefault(detectedLang,
                    LANGUAGE_INSTRUCTIONS.get("en")); // fallback to English

            log.info("Detected user language: {} for question: {}", detectedLang,
                    question.length() > 50 ? question.substring(0, 50) + "..." : question);

            // Fetch semantic RAG context from Vector DB
            String ragContext = fetchRagContext(question, projectId);

            // === PRE-PROCESSING: Sanitize context to remove Chinese text ===
            // This prevents Qwen from "catching" Chinese from the graph context.
            if (!"zh".equals(detectedLang)) {
                graphContext = sanitizeChineseFromContext(graphContext);
                ragContext = sanitizeChineseFromContext(ragContext);
            }

            // Build prompt with language instruction injected MULTIPLE TIMES
            String prompt = String.format(
                    "=== CRITICAL LANGUAGE RULE (MUST OBEY) ===\n" +
                    "%s\n" +
                    "=== END LANGUAGE RULE ===\n\n" +
                    "You are an AI assistant for a Project Knowledge Graph system.\n" +
                    "Current Project ID: %s.\n" +
                    "Tools are available to search nodes and perform impact analysis if needed.\n\n" +
                    "Knowledge Graph Context:\n%s\n\n" +
                    "Semantic Document Context:\n%s\n\n" +
                    "=== REMINDER: LANGUAGE RULE (OBEY OR FAIL) ===\n" +
                    "%s\n" +
                    "=== END REMINDER ===\n\n" +
                    "User question: %s\n\n" +
                    "=== FINAL WARNING: %s ===",
                    langInstruction, projectId, graphContext, ragContext,
                    langInstruction, question, langInstruction);

            String answer = assistant.chat(UUID.randomUUID().toString(), prompt);

            // === POST-PROCESSING: Force correct language ===
            // Qwen 2.5:7b often ignores language instructions when context contains Chinese.
            // Multi-layer defense: detect → translate (retry up to 3x) → strip as fallback
            if (!"zh".equals(detectedLang) && containsSignificantChinese(answer)) {
                log.warn("Response contains Chinese but user language is '{}'. Starting translation pipeline...", detectedLang);
                answer = translateWithRetry(answer, detectedLang, 3);

                // NUCLEAR FALLBACK: if still Chinese after 3 retries, strip Chinese entirely
                if (containsSignificantChinese(answer)) {
                    log.error("Translation failed after 3 retries. Applying nuclear strip.");
                    answer = stripChineseAndRegenerate(question, detectedLang, projectId);
                }
            }

            ChatResponse response = new ChatResponse();
            response.answer = answer;
            response.projectId = projectId;
            response.question = question;

            // Try to find referenced nodes
            response.referencedNodes = findReferencedNodes(answer, projectId);

            return response;
        } catch (Exception e) {
            log.error("Chat failed: {}", e.getMessage());
            ChatResponse errorResponse = new ChatResponse();
            errorResponse.question = question;
            errorResponse.answer = "I'm sorry, I encountered an error processing your question. "
                    + "Please ensure the AI service is running. Error: " + e.getMessage();
            errorResponse.referencedNodes = Collections.emptyList();
            return errorResponse;
        }
    }

    // =========================================================================
    //  CHINESE DETECTION & SANITIZATION
    // =========================================================================

    /** Regex pattern for CJK Unified Ideographs */
    private static final Pattern CJK_PATTERN = Pattern.compile("[\\u4E00-\\u9FFF\\u3400-\\u4DBF]");

    /**
     * Check if a response string contains significant Chinese text.
     * Threshold: 8% (lowered from 15% for better detection of mixed-language responses).
     */
    private boolean containsSignificantChinese(String text) {
        if (text == null || text.isBlank()) return false;

        int cjkCount = 0;
        int totalChars = 0;

        for (char c : text.toCharArray()) {
            if (Character.isWhitespace(c) || c == '\n' || c == '\r') continue;
            totalChars++;

            // CJK Unified Ideographs (Chinese characters)
            if ((c >= '\u4E00' && c <= '\u9FFF') || (c >= '\u3400' && c <= '\u4DBF')) {
                cjkCount++;
            }
        }

        if (totalChars == 0) return false;

        double ratio = (double) cjkCount / totalChars;
        log.debug("Chinese character ratio: {}/{} = {}%", cjkCount, totalChars, String.format("%.1f", ratio * 100));
        return ratio > 0.08; // More than 8% Chinese characters = significant
    }

    /**
     * PRE-PROCESSING: Remove Chinese characters from graph context BEFORE sending to model.
     * This prevents Qwen from "catching" Chinese language from node descriptions.
     * Keeps node IDs (SCREEN_1, REQ_001, etc.) intact.
     */
    private String sanitizeChineseFromContext(String context) {
        if (context == null) return context;

        StringBuilder sanitized = new StringBuilder();
        for (String line : context.split("\n")) {
            // Replace Chinese characters with empty string, keep everything else
            String cleaned = CJK_PATTERN.matcher(line).replaceAll("");
            // Remove consecutive spaces left over
            cleaned = cleaned.replaceAll("\\s{2,}", " ").trim();
            if (!cleaned.isBlank()) {
                sanitized.append(cleaned).append("\n");
            }
        }

        String result = sanitized.toString();
        if (!result.equals(context)) {
            log.info("Sanitized Chinese text from context. Before: {} chars, After: {} chars",
                    context.length(), result.length());
        }
        return result;
    }

    // =========================================================================
    //  TRANSLATION WITH RETRY
    // =========================================================================

    /**
     * Translate response with retry mechanism.
     * Each retry uses a progressively more aggressive prompt.
     */
    private String translateWithRetry(String chineseResponse, String targetLang, int maxRetries) {
        String current = chineseResponse;

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            log.info("Translation attempt {}/{} to '{}'", attempt, maxRetries, targetLang);

            try {
                String translationPrompt = buildTranslationPrompt(current, targetLang, attempt);
                String translated = chatModel.generate(translationPrompt);

                if (!containsSignificantChinese(translated)) {
                    log.info("Translation succeeded on attempt {}", attempt);
                    return translated;
                }

                log.warn("Attempt {} still contains Chinese. Retrying...", attempt);
                current = translated; // Use partially translated text for next attempt
            } catch (Exception e) {
                log.error("Translation attempt {} failed: {}", attempt, e.getMessage());
            }
        }

        log.error("All {} translation attempts failed.", maxRetries);
        return current;
    }

    /**
     * Build translation prompt with escalating aggressiveness per attempt.
     */
    private String buildTranslationPrompt(String text, String targetLang, int attempt) {
        String langName = getLangName(targetLang);

        if (attempt == 1) {
            // Attempt 1: Polite, clear instruction
            return String.format(
                    "Translate the following text to %s.\n" +
                    "Keep markdown formatting, bullet points, and proper nouns (like SCREEN_1, SCR_1) intact.\n" +
                    "Return ONLY the %s translation. No Chinese text. No explanations.\n\n%s",
                    langName, langName, text);
        } else if (attempt == 2) {
            // Attempt 2: Very aggressive, short text, in target language
            switch (targetLang) {
                case "vi":
                    return String.format(
                            "BẮT BUỘC DỊCH SANG TIẾNG VIỆT. KHÔNG ĐƯỢC VIẾT TIẾNG TRUNG.\n" +
                            "Chỉ trả về tiếng Việt. Giữ nguyên tên riêng.\n\n%s", text);
                case "ja":
                    return String.format("以下を日本語に翻訳。中国語禁止。日本語のみ返してください。\n\n%s", text);
                case "ko":
                    return String.format("아래를 한국어로 번역하세요. 중국어 금지. 한국어만 반환하세요.\n\n%s", text);
                default:
                    return String.format(
                            "TRANSLATE TO ENGLISH ONLY. NO CHINESE. Return ONLY English text.\n\n%s", text);
            }
        } else {
            // Attempt 3: ULTRA aggressive — only ask to translate individual sentences
            // Strip all Chinese first, then ask model to fill in gaps
            String stripped = CJK_PATTERN.matcher(text).replaceAll("[...]");
            switch (targetLang) {
                case "vi":
                    return String.format(
                            "Đoạn dưới đây có nhiều phần bị thiếu (đánh dấu [...]).\n" +
                            "Hãy viết lại hoàn chỉnh nội dung bằng TIẾNG VIỆT dựa trên ngữ cảnh.\n" +
                            "TUYỆT ĐỐI KHÔNG viết tiếng Trung.\n\n%s", stripped);
                default:
                    return String.format(
                            "Below is text with missing parts marked [...].\n" +
                            "Rewrite the complete content in %s based on context.\n" +
                            "ABSOLUTELY NO Chinese characters.\n\n%s", langName, stripped);
            }
        }
    }

    /**
     * NUCLEAR FALLBACK: If all translation attempts fail, regenerate the answer
     * from scratch with a minimal, Chinese-free prompt.
     */
    private String stripChineseAndRegenerate(String originalQuestion, String targetLang, String projectId) {
        try {
            log.warn("NUCLEAR FALLBACK: Regenerating answer without any Chinese context");
            String langName = getLangName(targetLang);

            // Build a minimal prompt with NO graph context (to avoid Chinese contamination)
            String minimalPrompt;
            switch (targetLang) {
                case "vi":
                    minimalPrompt = String.format(
                            "Bạn là trợ lý AI cho hệ thống Knowledge Graph. Project ID: %s.\n" +
                            "TOÀN BỘ câu trả lời PHẢI bằng Tiếng Việt. KHÔNG ĐƯỢC viết tiếng Trung.\n\n" +
                            "Câu hỏi: %s\n\n" +
                            "Hãy trả lời ngắn gọn bằng Tiếng Việt.",
                            projectId, originalQuestion);
                    break;
                default:
                    minimalPrompt = String.format(
                            "You are an AI assistant for a Knowledge Graph system. Project ID: %s.\n" +
                            "Your ENTIRE response MUST be in %s. NO Chinese characters allowed.\n\n" +
                            "Question: %s\n\nAnswer briefly in %s.",
                            projectId, langName, originalQuestion, langName);
                    break;
            }

            String answer = chatModel.generate(minimalPrompt);

            // If STILL Chinese, just strip Chinese characters as absolute last resort
            if (containsSignificantChinese(answer)) {
                log.error("ABSOLUTE LAST RESORT: Stripping Chinese characters from response");
                answer = CJK_PATTERN.matcher(answer).replaceAll("").replaceAll("\\s{2,}", " ").trim();
            }

            return answer;
        } catch (Exception e) {
            log.error("Nuclear fallback failed: {}", e.getMessage());
            return "Xin lỗi, tôi gặp lỗi khi xử lý câu hỏi. Vui lòng thử lại.";
        }
    }

    private String getLangName(String langCode) {
        return switch (langCode) {
            case "vi" -> "Vietnamese (Tiếng Việt)";
            case "ja" -> "Japanese (日本語)";
            case "ko" -> "Korean (한국어)";
            case "fr" -> "French (Français)";
            case "zh" -> "Chinese (中文)";
            default -> "English";
        };
    }

    /**
     * Detect the dominant language of the user's question by analyzing Unicode character ranges.
     * This is a fast heuristic — no external API needed.
     * 
     * Strategy: count characters belonging to each language's script, then pick the dominant one.
     * Vietnamese uses Latin script + diacritics (ă, ơ, ư, ê, ô, đ, etc.)
     * Japanese uses Hiragana/Katakana
     * Korean uses Hangul
     * Chinese uses CJK Unified Ideographs (but we check for Vietnamese/Japanese/Korean first)
     */
    private String detectLanguage(String text) {
        if (text == null || text.isBlank()) return "en";

        int vietnameseMarkers = 0;
        int japaneseChars = 0;  // Hiragana + Katakana
        int koreanChars = 0;    // Hangul
        int cjkChars = 0;       // CJK Unified Ideographs (Chinese)
        int latinChars = 0;
        int totalAlpha = 0;

        // Vietnamese-specific diacritical characters (beyond basic Latin)
        String vietnameseDiacritics = "àáảãạăắằẳẵặâấầẩẫậèéẻẽẹêếềểễệìíỉĩịòóỏõọôốồổỗộơớờởỡợùúủũụưứừửữựỳýỷỹỵđ" +
                "ÀÁẢÃẠĂẮẰẲẴẶÂẤẦẨẪẬÈÉẺẼẸÊẾỀỂỄỆÌÍỈĨỊÒÓỎÕỌÔỐỒỔỖỘƠỚỜỞỠỢÙÚỦŨỤƯỨỪỬỮỰỲÝỶỸỴĐ";

        for (char c : text.toCharArray()) {
            if (!Character.isLetterOrDigit(c)) continue;
            totalAlpha++;

            if (vietnameseDiacritics.indexOf(c) >= 0) {
                vietnameseMarkers++;
            } else if (c >= '\u3040' && c <= '\u30FF') {
                // Hiragana (3040-309F) + Katakana (30A0-30FF)
                japaneseChars++;
            } else if (c >= '\uAC00' && c <= '\uD7AF') {
                // Hangul Syllables
                koreanChars++;
            } else if ((c >= '\u4E00' && c <= '\u9FFF') || (c >= '\u3400' && c <= '\u4DBF')) {
                // CJK Unified Ideographs
                cjkChars++;
            } else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) {
                latinChars++;
            }
        }

        // Vietnamese check first: if there are Vietnamese diacritics, it's Vietnamese
        if (vietnameseMarkers >= 2) return "vi";
        // Even 1 Vietnamese diacritic in a short question is strong signal
        if (vietnameseMarkers >= 1 && totalAlpha < 30) return "vi";

        // Japanese: Hiragana/Katakana present
        if (japaneseChars >= 2) return "ja";

        // Korean: Hangul present
        if (koreanChars >= 2) return "ko";

        // Chinese: CJK ideographs without Japanese kana
        if (cjkChars >= 2 && japaneseChars == 0) return "zh";

        // French detection (basic: è, é, ê, ë, à, â, ç, ù, û, ü, ô, î, ï)
        String frenchSpecific = "çùûüîïœæ";
        for (char c : text.toCharArray()) {
            if (frenchSpecific.indexOf(Character.toLowerCase(c)) >= 0) return "fr";
        }

        // Default to English for Latin-script text
        return "en";
    }

    private String buildGraphContext(String projectId) {
        StringBuilder context = new StringBuilder();

        // Get all nodes
        List<KnowledgeNode> nodes = graphService.findByProject(projectId);
        if (nodes.isEmpty()) {
            return "No knowledge data available for this project.";
        }

        // Group by type
        Map<String, List<KnowledgeNode>> grouped = nodes.stream()
                .collect(Collectors.groupingBy(n -> n.getType() != null ? n.getType() : "UNKNOWN"));

        for (Map.Entry<String, List<KnowledgeNode>> entry : grouped.entrySet()) {
            context.append("\n== ").append(entry.getKey()).append(" ==\n");
            for (KnowledgeNode node : entry.getValue()) {
                context.append(String.format("- %s: %s",
                        node.getBusinessId(), node.getName()));
                if (node.getDescription() != null) {
                    context.append(" — ").append(node.getDescription());
                }
                context.append(String.format(" [confidence: %.0f%%, status: %s]",
                        node.getConfidence() * 100, node.getStatus()));
                context.append("\n");
            }
        }

        // Get relationships
        GraphDataDto graphData = graphService.getGraphData(projectId, null);
        if (graphData.getEdges() != null && !graphData.getEdges().isEmpty()) {
            context.append("\n== RELATIONSHIPS ==\n");
            Map<String, String> idToBusinessId = new HashMap<>();
            for (GraphDataDto.GraphNodeDto n : graphData.getNodes()) {
                idToBusinessId.put(n.getId(), n.getBusinessId());
            }
            for (GraphDataDto.GraphEdgeDto edge : graphData.getEdges()) {
                String from = idToBusinessId.getOrDefault(edge.getFrom(), edge.getFrom());
                String to = idToBusinessId.getOrDefault(edge.getTo(), edge.getTo());
                context.append(String.format("- %s -[%s]-> %s",
                        from, edge.getRelationshipType(), to));
                if (edge.getTrigger() != null) {
                    context.append(" (trigger: ").append(edge.getTrigger()).append(")");
                }
                context.append(String.format(" [confidence: %.0f%%]", edge.getConfidence() * 100));
                context.append("\n");
            }
        }

        return context.toString();
    }

    private String fetchRagContext(String question, String projectId) {
        try {
            var queryEmbedding = embeddingModel.embed(question).content();
            
            // In 0.35.0, search with EmbeddingSearchRequest
            var searchRequest = EmbeddingSearchRequest.builder()
                    .queryEmbedding(queryEmbedding)
                    .maxResults(5)
                    .minScore(0.7)
                    .build();
                    
            List<EmbeddingMatch<TextSegment>> matches = embeddingStore.search(searchRequest).matches();
            
            StringBuilder ragContext = new StringBuilder();
            boolean found = false;
            for (EmbeddingMatch<TextSegment> match : matches) {
                // Manually filter by projectId since metadata filtering syntax varies by store
                if (projectId.equals(match.embedded().metadata().getString("projectId"))) {
                    ragContext.append("- [Doc: ")
                              .append(match.embedded().metadata().getString("filename"))
                              .append(", Page: ")
                              .append(match.embedded().metadata().getString("pageNumber"))
                              .append("] ")
                              .append(match.embedded().text())
                              .append("\n");
                    found = true;
                }
            }
            if (!found) {
                return "No semantic document matches found.";
            }
            return ragContext.toString();
        } catch (Exception e) {
            log.warn("Failed to fetch RAG context: {}", e.getMessage());
            return "Semantic search unavailable.";
        }
    }

    private List<String> findReferencedNodes(String answer, String projectId) {
        List<String> referenced = new ArrayList<>();
        List<KnowledgeNode> allNodes = graphService.findByProject(projectId);
        for (KnowledgeNode node : allNodes) {
            if (node.getBusinessId() != null && answer.contains(node.getBusinessId())) {
                referenced.add(node.getBusinessId());
            }
        }
        return referenced;
    }

    public static class ChatResponse {
        public String question;
        public String answer;
        public String projectId;
        public List<String> referencedNodes;
    }
}
