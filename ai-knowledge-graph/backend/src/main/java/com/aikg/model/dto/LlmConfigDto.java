package com.aikg.model.dto;

import java.util.List;

/**
 * DTO for LLM configuration — used by LlmSettingsController for 
 * runtime provider switching and connection testing.
 */
public class LlmConfigDto {

    private String provider;
    private String apiKey;
    private String modelName;
    private String baseUrl;
    private String maskedApiKey;
    private String status;
    private String testResult;
    private List<ProviderInfo> availableProviders;

    // ── Getters & Setters ──

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getMaskedApiKey() { return maskedApiKey; }
    public void setMaskedApiKey(String maskedApiKey) { this.maskedApiKey = maskedApiKey; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getTestResult() { return testResult; }
    public void setTestResult(String testResult) { this.testResult = testResult; }

    public List<ProviderInfo> getAvailableProviders() { return availableProviders; }
    public void setAvailableProviders(List<ProviderInfo> availableProviders) { this.availableProviders = availableProviders; }

    /**
     * Describes a supported LLM provider.
     */
    public static class ProviderInfo {
        private String id;
        private String name;
        private String defaultModel;
        private boolean requiresApiKey;
        private boolean requiresBaseUrl;

        public ProviderInfo() {}

        public ProviderInfo(String id, String name, String defaultModel, boolean requiresApiKey, boolean requiresBaseUrl) {
            this.id = id;
            this.name = name;
            this.defaultModel = defaultModel;
            this.requiresApiKey = requiresApiKey;
            this.requiresBaseUrl = requiresBaseUrl;
        }

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getDefaultModel() { return defaultModel; }
        public void setDefaultModel(String defaultModel) { this.defaultModel = defaultModel; }

        public boolean isRequiresApiKey() { return requiresApiKey; }
        public void setRequiresApiKey(boolean requiresApiKey) { this.requiresApiKey = requiresApiKey; }

        public boolean isRequiresBaseUrl() { return requiresBaseUrl; }
        public void setRequiresBaseUrl(boolean requiresBaseUrl) { this.requiresBaseUrl = requiresBaseUrl; }
    }
}
