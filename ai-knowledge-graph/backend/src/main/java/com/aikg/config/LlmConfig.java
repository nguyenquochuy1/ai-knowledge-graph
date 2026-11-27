package com.aikg.config;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

/**
 * LLM Configuration — abstracts the LLM provider so we can swap between
 * Ollama, OpenAI, Gemini, Claude, Custom etc. without changing business logic.
 *
 * Supports runtime provider switching via {@link #rebuildModel}.
 * All services inject a single {@link ChatLanguageModel} bean which delegates
 * to the active model held in an {@link AtomicReference}.
 */
@Configuration
public class LlmConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmConfig.class);

    // ── Current active config (mutable for runtime switching) ──
    private volatile String activeProvider;
    private final AtomicReference<ChatLanguageModel> activeModel = new AtomicReference<>();

    // ── Ollama ──
    @Value("${aikg.llm.provider:ollama}")
    private String provider;

    @Value("${aikg.llm.ollama.base-url:http://localhost:11434}")
    private String ollamaBaseUrl;

    @Value("${aikg.llm.ollama.model-name:qwen2.5:7b}")
    private String ollamaModelName;

    @Value("${aikg.llm.ollama.temperature:0.1}")
    private double ollamaTemperature;

    @Value("${aikg.llm.ollama.timeout-seconds:120}")
    private int ollamaTimeout;

    // ── OpenAI ──
    @Value("${aikg.llm.openai.api-key:}")
    private String openaiApiKey;

    @Value("${aikg.llm.openai.model-name:gpt-4o-mini}")
    private String openaiModelName;

    @Value("${aikg.llm.openai.temperature:0.1}")
    private double openaiTemperature;

    @Value("${aikg.llm.openai.timeout-seconds:120}")
    private int openaiTimeout;

    @Value("${aikg.llm.openai.max-tokens:4096}")
    private int openaiMaxTokens;

    // ── Google Gemini ──
    @Value("${aikg.llm.gemini.api-key:}")
    private String geminiApiKey;

    @Value("${aikg.llm.gemini.model-name:gemini-2.0-flash}")
    private String geminiModelName;

    @Value("${aikg.llm.gemini.temperature:0.1}")
    private double geminiTemperature;

    @Value("${aikg.llm.gemini.timeout-seconds:120}")
    private int geminiTimeout;

    // ── Anthropic Claude ──
    @Value("${aikg.llm.claude.api-key:}")
    private String claudeApiKey;

    @Value("${aikg.llm.claude.model-name:claude-sonnet-4-20250514}")
    private String claudeModelName;

    @Value("${aikg.llm.claude.temperature:0.1}")
    private double claudeTemperature;

    @Value("${aikg.llm.claude.timeout-seconds:120}")
    private int claudeTimeout;

    @Value("${aikg.llm.claude.max-tokens:4096}")
    private int claudeMaxTokens;

    // ── Custom (OpenAI-compatible) ──
    @Value("${aikg.llm.custom.base-url:http://localhost:8000/v1}")
    private String customBaseUrl;

    @Value("${aikg.llm.custom.api-key:}")
    private String customApiKey;

    @Value("${aikg.llm.custom.model-name:default}")
    private String customModelName;

    @Value("${aikg.llm.custom.temperature:0.1}")
    private double customTemperature;

    @Value("${aikg.llm.custom.timeout-seconds:120}")
    private int customTimeout;

    /**
     * Primary ChatLanguageModel bean — delegates to the active model.
     * All services (ChatService, EntityExtractor, RelationshipExtractor,
     * ConflictDetectionService, JiraMatchService) inject this single bean.
     */
    @Bean
    public ChatLanguageModel chatLanguageModel() {
        ChatLanguageModel model = buildModel(provider.toLowerCase());
        activeModel.set(model);
        activeProvider = provider.toLowerCase();
        log.info("LLM Provider initialized: {} (model: {})", activeProvider, getActiveModelName());
        return new DelegatingChatModel(activeModel);
    }

    // =========================================================================
    //  RUNTIME SWITCHING
    // =========================================================================

    /**
     * Rebuild the active LLM model at runtime — called by LlmSettingsController.
     * All services automatically use the new model without restart.
     *
     * @param newProvider provider name (ollama, openai, gemini, claude, custom)
     * @param apiKey      API key (null to use config default)
     * @param modelName   model name (null to use config default)
     * @param baseUrl     base URL for custom provider (null to use config default)
     */
    public void rebuildModel(String newProvider, String apiKey, String modelName, String baseUrl) {
        String p = newProvider.toLowerCase();

        // Override config values if provided
        switch (p) {
            case "openai" -> {
                if (apiKey != null && !apiKey.isBlank()) this.openaiApiKey = apiKey;
                if (modelName != null && !modelName.isBlank()) this.openaiModelName = modelName;
            }
            case "gemini" -> {
                if (apiKey != null && !apiKey.isBlank()) this.geminiApiKey = apiKey;
                if (modelName != null && !modelName.isBlank()) this.geminiModelName = modelName;
            }
            case "claude" -> {
                if (apiKey != null && !apiKey.isBlank()) this.claudeApiKey = apiKey;
                if (modelName != null && !modelName.isBlank()) this.claudeModelName = modelName;
            }
            case "custom" -> {
                if (apiKey != null && !apiKey.isBlank()) this.customApiKey = apiKey;
                if (modelName != null && !modelName.isBlank()) this.customModelName = modelName;
                if (baseUrl != null && !baseUrl.isBlank()) this.customBaseUrl = baseUrl;
            }
            case "ollama" -> {
                if (modelName != null && !modelName.isBlank()) this.ollamaModelName = modelName;
                if (baseUrl != null && !baseUrl.isBlank()) this.ollamaBaseUrl = baseUrl;
            }
        }

        ChatLanguageModel newModel = buildModel(p);
        activeModel.set(newModel);
        activeProvider = p;
        log.info("LLM Provider switched to: {} (model: {})", p, getActiveModelName());
    }

    /**
     * Test connection to an LLM provider by sending a simple prompt.
     */
    public String testConnection(String testProvider, String apiKey, String modelName, String baseUrl) {
        try {
            ChatLanguageModel testModel = buildTestModel(testProvider.toLowerCase(), apiKey, modelName, baseUrl);
            String response = testModel.generate("Say 'OK' in one word.");
            return "SUCCESS: " + response.trim();
        } catch (Exception e) {
            log.error("LLM connection test failed for provider '{}': {}", testProvider, e.getMessage());
            return "FAILED: " + e.getMessage();
        }
    }

    // =========================================================================
    //  GETTERS (for LlmSettingsController)
    // =========================================================================

    public String getActiveProvider() {
        return activeProvider;
    }

    public String getActiveModelName() {
        return switch (activeProvider) {
            case "ollama" -> ollamaModelName;
            case "openai" -> openaiModelName;
            case "gemini" -> geminiModelName;
            case "claude" -> claudeModelName;
            case "custom" -> customModelName;
            default -> "unknown";
        };
    }

    public String getActiveBaseUrl() {
        return switch (activeProvider) {
            case "ollama" -> ollamaBaseUrl;
            case "custom" -> customBaseUrl;
            default -> null;
        };
    }

    /** Returns masked API key for safe display (e.g., "sk-****abcd") */
    public String getMaskedApiKey() {
        String key = switch (activeProvider) {
            case "openai" -> openaiApiKey;
            case "gemini" -> geminiApiKey;
            case "claude" -> claudeApiKey;
            case "custom" -> customApiKey;
            default -> "";
        };
        return maskApiKey(key);
    }

    // =========================================================================
    //  MODEL BUILDERS
    // =========================================================================

    private ChatLanguageModel buildModel(String p) {
        return switch (p) {
            case "ollama" -> OllamaChatModel.builder()
                    .baseUrl(ollamaBaseUrl)
                    .modelName(ollamaModelName)
                    .temperature(ollamaTemperature)
                    .timeout(Duration.ofSeconds(ollamaTimeout))
                    .build();

            case "openai" -> {
                validateApiKey(openaiApiKey, "OpenAI");
                yield OpenAiChatModel.builder()
                        .apiKey(openaiApiKey)
                        .modelName(openaiModelName)
                        .temperature(openaiTemperature)
                        .timeout(Duration.ofSeconds(openaiTimeout))
                        .maxTokens(openaiMaxTokens)
                        .build();
            }

            case "gemini" -> {
                validateApiKey(geminiApiKey, "Gemini");
                yield GoogleAiGeminiChatModel.builder()
                        .apiKey(geminiApiKey)
                        .modelName(geminiModelName)
                        .temperature(geminiTemperature)
                        .timeout(Duration.ofSeconds(geminiTimeout))
                        .build();
            }

            case "claude" -> {
                validateApiKey(claudeApiKey, "Claude");
                yield AnthropicChatModel.builder()
                        .apiKey(claudeApiKey)
                        .modelName(claudeModelName)
                        .temperature(claudeTemperature)
                        .timeout(Duration.ofSeconds(claudeTimeout))
                        .maxTokens(claudeMaxTokens)
                        .build();
            }

            case "custom" -> {
                validateApiKey(customApiKey, "Custom");
                yield OpenAiChatModel.builder()
                        .baseUrl(customBaseUrl)
                        .apiKey(customApiKey)
                        .modelName(customModelName)
                        .temperature(customTemperature)
                        .timeout(Duration.ofSeconds(customTimeout))
                        .build();
            }

            default -> throw new IllegalArgumentException(
                    "Unsupported LLM provider: " + p +
                    ". Supported: ollama, openai, gemini, claude, custom");
        };
    }

    /**
     * Build a temporary model for connection testing — uses provided params
     * without mutating the class-level config fields.
     */
    private ChatLanguageModel buildTestModel(String p, String apiKey, String modelName, String baseUrl) {
        return switch (p) {
            case "ollama" -> OllamaChatModel.builder()
                    .baseUrl(baseUrl != null && !baseUrl.isBlank() ? baseUrl : ollamaBaseUrl)
                    .modelName(modelName != null && !modelName.isBlank() ? modelName : ollamaModelName)
                    .temperature(ollamaTemperature)
                    .timeout(Duration.ofSeconds(30))
                    .build();

            case "openai" -> {
                String key = apiKey != null && !apiKey.isBlank() ? apiKey : openaiApiKey;
                validateApiKey(key, "OpenAI");
                yield OpenAiChatModel.builder()
                        .apiKey(key)
                        .modelName(modelName != null && !modelName.isBlank() ? modelName : openaiModelName)
                        .temperature(openaiTemperature)
                        .timeout(Duration.ofSeconds(30))
                        .maxTokens(100)
                        .build();
            }

            case "gemini" -> {
                String key = apiKey != null && !apiKey.isBlank() ? apiKey : geminiApiKey;
                validateApiKey(key, "Gemini");
                yield GoogleAiGeminiChatModel.builder()
                        .apiKey(key)
                        .modelName(modelName != null && !modelName.isBlank() ? modelName : geminiModelName)
                        .temperature(geminiTemperature)
                        .timeout(Duration.ofSeconds(30))
                        .build();
            }

            case "claude" -> {
                String key = apiKey != null && !apiKey.isBlank() ? apiKey : claudeApiKey;
                validateApiKey(key, "Claude");
                yield AnthropicChatModel.builder()
                        .apiKey(key)
                        .modelName(modelName != null && !modelName.isBlank() ? modelName : claudeModelName)
                        .temperature(claudeTemperature)
                        .timeout(Duration.ofSeconds(30))
                        .maxTokens(100)
                        .build();
            }

            case "custom" -> {
                String key = apiKey != null && !apiKey.isBlank() ? apiKey : customApiKey;
                validateApiKey(key, "Custom");
                yield OpenAiChatModel.builder()
                        .baseUrl(baseUrl != null && !baseUrl.isBlank() ? baseUrl : customBaseUrl)
                        .apiKey(key)
                        .modelName(modelName != null && !modelName.isBlank() ? modelName : customModelName)
                        .temperature(customTemperature)
                        .timeout(Duration.ofSeconds(30))
                        .build();
            }

            default -> throw new IllegalArgumentException("Unsupported provider for test: " + p);
        };
    }

    // =========================================================================
    //  UTILITIES
    // =========================================================================

    private void validateApiKey(String key, String providerName) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException(
                    providerName + " API key is required. Set it via environment variable or application.yml");
        }
    }

    private String maskApiKey(String key) {
        if (key == null || key.length() < 8) return "****";
        return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
    }

    // =========================================================================
    //  DELEGATING WRAPPER
    // =========================================================================

    /**
     * A ChatLanguageModel wrapper that delegates to the current active model.
     * This allows runtime switching without re-creating Spring beans.
     *
     * Only the core {@code generate(List<ChatMessage>)} method needs delegation —
     * all convenience overloads in the interface route through it.
     */
    private static class DelegatingChatModel implements ChatLanguageModel {

        private final AtomicReference<ChatLanguageModel> delegate;

        DelegatingChatModel(AtomicReference<ChatLanguageModel> delegate) {
            this.delegate = delegate;
        }

        @Override
        public String generate(String text) {
            return delegate.get().generate(text);
        }

        @Override
        public dev.langchain4j.model.output.Response<dev.langchain4j.data.message.AiMessage> generate(
                java.util.List<dev.langchain4j.data.message.ChatMessage> messages) {
            return delegate.get().generate(messages);
        }

        @Override
        public dev.langchain4j.model.output.Response<dev.langchain4j.data.message.AiMessage> generate(
                java.util.List<dev.langchain4j.data.message.ChatMessage> messages,
                java.util.List<dev.langchain4j.agent.tool.ToolSpecification> toolSpecifications) {
            return delegate.get().generate(messages, toolSpecifications);
        }
    }
}
