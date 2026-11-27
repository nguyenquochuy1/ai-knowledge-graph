import { useState, useEffect } from 'react';
import api from '../services/api';
import './SettingsPage.css';

/**
 * LLM Settings Page — allows runtime switching between providers
 * (Ollama, OpenAI, Gemini, Claude, Custom) without server restart.
 */

/** Fallback provider list — used when backend is not yet available */
const DEFAULT_PROVIDERS = [
  { id: 'ollama', name: 'Ollama (Private/Local)', defaultModel: 'qwen2.5:7b', requiresApiKey: false, requiresBaseUrl: true },
  { id: 'openai', name: 'OpenAI', defaultModel: 'gpt-4o-mini', requiresApiKey: true, requiresBaseUrl: false },
  { id: 'gemini', name: 'Google Gemini', defaultModel: 'gemini-2.0-flash', requiresApiKey: true, requiresBaseUrl: false },
  { id: 'claude', name: 'Anthropic Claude', defaultModel: 'claude-sonnet-4-20250514', requiresApiKey: true, requiresBaseUrl: false },
  { id: 'custom', name: 'Custom (OpenAI-compatible)', defaultModel: 'default', requiresApiKey: true, requiresBaseUrl: true },
];

export default function SettingsPage() {
  const [providers, setProviders] = useState(DEFAULT_PROVIDERS);
  const [currentConfig, setCurrentConfig] = useState(null);
  const [selectedProvider, setSelectedProvider] = useState('ollama');
  const [apiKey, setApiKey] = useState('');
  const [modelName, setModelName] = useState('qwen2.5:7b');
  const [baseUrl, setBaseUrl] = useState('http://localhost:11434');
  const [testResult, setTestResult] = useState(null);
  const [isTesting, setIsTesting] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const [saveSuccess, setSaveSuccess] = useState(false);
  const [error, setError] = useState(null);
  const [backendOnline, setBackendOnline] = useState(false);

  useEffect(() => {
    loadConfig();
    loadProviders();
  }, []);

  const loadConfig = async () => {
    try {
      const config = await api.getLlmConfig();
      setCurrentConfig(config);
      setSelectedProvider(config.provider || 'ollama');
      setModelName(config.modelName || '');
      setBaseUrl(config.baseUrl || '');
      setBackendOnline(true);
    } catch (e) {
      setBackendOnline(false);
      // Don't show error — backend may just not be started yet
    }
  };

  const loadProviders = async () => {
    try {
      const data = await api.getLlmProviders();
      if (data && data.length > 0) {
        setProviders(data);
      }
    } catch (e) {
      // Use DEFAULT_PROVIDERS fallback (already set as initial state)
    }
  };

  const handleProviderChange = (providerId) => {
    setSelectedProvider(providerId);
    setApiKey('');
    setTestResult(null);
    setSaveSuccess(false);
    setError(null);

    const provider = providers.find(p => p.id === providerId);
    if (provider) {
      setModelName(provider.defaultModel || '');
      setBaseUrl(providerId === 'ollama' ? 'http://localhost:11434' :
                 providerId === 'custom' ? 'http://localhost:8000/v1' : '');
    }
  };

  const handleTest = async () => {
    setIsTesting(true);
    setTestResult(null);
    setError(null);
    try {
      const result = await api.testLlmConnection({
        provider: selectedProvider,
        apiKey: apiKey || undefined,
        modelName: modelName || undefined,
        baseUrl: baseUrl || undefined,
      });
      setTestResult(result);
    } catch (e) {
      setTestResult({ status: 'FAILED', testResult: e.message });
    }
    setIsTesting(false);
  };

  const handleSave = async () => {
    setIsSaving(true);
    setSaveSuccess(false);
    setError(null);
    try {
      const result = await api.updateLlmConfig({
        provider: selectedProvider,
        apiKey: apiKey || undefined,
        modelName: modelName || undefined,
        baseUrl: baseUrl || undefined,
      });
      if (result.status === 'ERROR') {
        setError(result.testResult || 'Failed to update configuration');
      } else {
        setCurrentConfig(result);
        setSaveSuccess(true);
        setApiKey('');
        setTimeout(() => setSaveSuccess(false), 3000);
      }
    } catch (e) {
      setError(e.message || 'Failed to save configuration');
    }
    setIsSaving(false);
  };

  const selectedProviderInfo = providers.find(p => p.id === selectedProvider);

  const providerIcons = {
    ollama: '🦙',
    openai: '🤖',
    gemini: '✨',
    claude: '🟠',
    custom: '🔧',
  };

  return (
    <div className="settings-page">
      <div className="settings-header">
        <h1 className="settings-title">
          <span className="settings-title-icon">⚙️</span>
          LLM Settings
        </h1>
        {!backendOnline && (
          <div className="settings-offline-badge">⚠️ Backend offline — start <code>run.ps1</code> first</div>
        )}
      </div>

      {/* Provider Selection — horizontal pills */}
      <div className="provider-pills">
        {providers.map(p => (
          <button
            key={p.id}
            id={`provider-${p.id}`}
            className={`provider-pill ${selectedProvider === p.id ? 'selected' : ''} ${currentConfig?.provider === p.id ? 'current' : ''}`}
            onClick={() => handleProviderChange(p.id)}
          >
            <span className="pill-icon">{providerIcons[p.id] || '🔧'}</span>
            <span className="pill-name">{p.name}</span>
            {currentConfig?.provider === p.id && <span className="pill-active">●</span>}
          </button>
        ))}
      </div>

      {/* Configuration Form — compact */}
      <div className="settings-form-compact">
        {selectedProviderInfo?.requiresApiKey && (
          <div className="form-row">
            <label className="form-label-inline">API Key</label>
            <input
              id="llm-api-key"
              type="password"
              className="form-input"
              placeholder={currentConfig?.provider === selectedProvider && currentConfig?.maskedApiKey !== '****'
                ? `Current: ${currentConfig.maskedApiKey}`
                : 'Enter API key...'}
              value={apiKey}
              onChange={e => setApiKey(e.target.value)}
              autoComplete="new-password"
            />
          </div>
        )}

        {selectedProviderInfo?.requiresBaseUrl && (
          <div className="form-row">
            <label className="form-label-inline">Base URL</label>
            <input
              id="llm-base-url"
              type="text"
              className="form-input"
              placeholder={selectedProvider === 'ollama' ? 'http://localhost:11434' : 'http://localhost:8000/v1'}
              value={baseUrl}
              onChange={e => setBaseUrl(e.target.value)}
            />
          </div>
        )}

        <div className="form-row">
          <label className="form-label-inline">Model</label>
          <input
            id="llm-model-name"
            type="text"
            className="form-input"
            placeholder={selectedProviderInfo?.defaultModel || 'Model name'}
            value={modelName}
            onChange={e => setModelName(e.target.value)}
          />
        </div>

        {/* Actions inline */}
        <div className="form-row form-actions-row">
          <button
            id="btn-test-connection"
            className={`btn btn-test ${testResult?.status === 'OK' ? 'success' : testResult?.status === 'FAILED' ? 'failed' : ''}`}
            onClick={handleTest}
            disabled={isTesting}
          >
            {isTesting ? <><span className="spinner"></span> Testing...</>
              : testResult?.status === 'OK' ? <>✅ OK</>
              : testResult?.status === 'FAILED' ? <>❌ Retry</>
              : <>🔌 Test</>}
          </button>
          <button
            id="btn-save-config"
            className="btn btn-primary btn-save"
            onClick={handleSave}
            disabled={isSaving}
          >
            {isSaving ? <><span className="spinner"></span> Saving...</>
              : saveSuccess ? <>✅ Saved!</>
              : <>💾 Save & Apply</>}
          </button>
        </div>
      </div>

      {/* Feedback messages */}
      {testResult && (
        <div className={`settings-toast ${testResult.status === 'OK' ? 'success' : 'error'}`}>
          {testResult.status === 'OK' ? '✅' : '❌'} {testResult.testResult}
        </div>
      )}
      {error && <div className="settings-toast error">❌ {error}</div>}
      {saveSuccess && (
        <div className="settings-toast success">
          ✅ Now using <strong>{selectedProviderInfo?.name}</strong> ({modelName})
        </div>
      )}
    </div>
  );
}

