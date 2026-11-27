package com.aikg.controller;

import com.aikg.config.LlmConfig;
import com.aikg.model.dto.LlmConfigDto;
import com.aikg.model.dto.LlmConfigDto.ProviderInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST Controller for managing LLM provider settings at runtime.
 * Allows switching between Ollama, OpenAI, Gemini, Claude, and Custom
 * providers without restarting the server.
 */
@RestController
@RequestMapping("/api/llm")
public class LlmSettingsController {

    private static final Logger log = LoggerFactory.getLogger(LlmSettingsController.class);

    private final LlmConfig llmConfig;

    /** All supported providers with metadata */
    private static final List<ProviderInfo> SUPPORTED_PROVIDERS = List.of(
            new ProviderInfo("ollama", "Ollama (Private/Local)", "qwen2.5:7b", false, true),
            new ProviderInfo("openai", "OpenAI", "gpt-4o-mini", true, false),
            new ProviderInfo("gemini", "Google Gemini", "gemini-2.0-flash", true, false),
            new ProviderInfo("claude", "Anthropic Claude", "claude-sonnet-4-20250514", true, false),
            new ProviderInfo("custom", "Custom (OpenAI-compatible)", "default", true, true)
    );

    public LlmSettingsController(LlmConfig llmConfig) {
        this.llmConfig = llmConfig;
    }

    /**
     * GET /api/llm/config — Get current LLM configuration.
     * API key is masked for security.
     */
    @GetMapping("/config")
    public ResponseEntity<LlmConfigDto> getConfig() {
        LlmConfigDto dto = new LlmConfigDto();
        dto.setProvider(llmConfig.getActiveProvider());
        dto.setModelName(llmConfig.getActiveModelName());
        dto.setBaseUrl(llmConfig.getActiveBaseUrl());
        dto.setMaskedApiKey(llmConfig.getMaskedApiKey());
        dto.setStatus("ACTIVE");
        return ResponseEntity.ok(dto);
    }

    /**
     * PUT /api/llm/config — Update LLM provider at runtime.
     * Rebuilds the ChatLanguageModel bean atomically.
     */
    @PutMapping("/config")
    public ResponseEntity<LlmConfigDto> updateConfig(@RequestBody LlmConfigDto request) {
        String provider = request.getProvider();
        if (provider == null || provider.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        // Validate provider name
        boolean validProvider = SUPPORTED_PROVIDERS.stream()
                .anyMatch(p -> p.getId().equalsIgnoreCase(provider));
        if (!validProvider) {
            LlmConfigDto error = new LlmConfigDto();
            error.setStatus("ERROR");
            error.setTestResult("Unsupported provider: " + provider +
                    ". Supported: ollama, openai, gemini, claude, custom");
            return ResponseEntity.badRequest().body(error);
        }

        try {
            llmConfig.rebuildModel(
                    provider,
                    request.getApiKey(),
                    request.getModelName(),
                    request.getBaseUrl()
            );

            log.info("LLM provider switched to: {} by user", provider);

            LlmConfigDto response = new LlmConfigDto();
            response.setProvider(llmConfig.getActiveProvider());
            response.setModelName(llmConfig.getActiveModelName());
            response.setBaseUrl(llmConfig.getActiveBaseUrl());
            response.setMaskedApiKey(llmConfig.getMaskedApiKey());
            response.setStatus("ACTIVE");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to switch LLM provider: {}", e.getMessage());
            LlmConfigDto error = new LlmConfigDto();
            error.setProvider(provider);
            error.setStatus("ERROR");
            error.setTestResult(e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }

    /**
     * GET /api/llm/providers — List all supported providers with metadata.
     */
    @GetMapping("/providers")
    public ResponseEntity<List<ProviderInfo>> getProviders() {
        return ResponseEntity.ok(SUPPORTED_PROVIDERS);
    }

    /**
     * POST /api/llm/test — Test connection to an LLM provider.
     * Does NOT change the active provider.
     */
    @PostMapping("/test")
    public ResponseEntity<LlmConfigDto> testConnection(@RequestBody LlmConfigDto request) {
        String provider = request.getProvider();
        if (provider == null || provider.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        log.info("Testing LLM connection: provider={}, model={}", provider, request.getModelName());

        String result = llmConfig.testConnection(
                provider,
                request.getApiKey(),
                request.getModelName(),
                request.getBaseUrl()
        );

        LlmConfigDto response = new LlmConfigDto();
        response.setProvider(provider);
        response.setModelName(request.getModelName());
        response.setTestResult(result);
        response.setStatus(result.startsWith("SUCCESS") ? "OK" : "FAILED");
        return ResponseEntity.ok(response);
    }
}
