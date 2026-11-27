const API_BASE = 'http://localhost:8080/api';

const originalFetch = window.fetch;
const fetch = async (url, options = {}) => {
  const token = localStorage.getItem('jwtToken');
  const headers = new Headers(options.headers || {});
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  const response = await originalFetch(url, { ...options, headers });
  if (response.status === 401 || response.status === 403) {
    localStorage.removeItem('jwtToken');
    window.location.reload();
  }
  return response;
};

/**
 * API service for communicating with the Spring Boot backend.
 */
const api = {
  // ── Projects ──
  async getProjects() {
    const res = await fetch(`${API_BASE}/projects`);
    if (!res.ok) throw new Error('Failed to fetch projects');
    return res.json();
  },

  async createProject(name, description = '', jiraHost = '', jiraToken = '', gitRepoUrl = '') {
    const res = await fetch(`${API_BASE}/projects`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name, description, jiraHost, jiraToken, gitRepoUrl }),
    });
    return res.json();
  },

  async updateProject(projectId, jiraHost = '', jiraToken = '', gitRepoUrl = '') {
    const res = await fetch(`${API_BASE}/projects/${projectId}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ jiraHost, jiraToken, gitRepoUrl }),
    });
    return res.json();
  },

  async deleteProject(projectId) {
    const res = await fetch(`${API_BASE}/projects/${projectId}`, {
      method: 'DELETE',
    });
    if (!res.ok) throw new Error('Failed to delete project');
  },

  async getDashboard(projectId) {
    const res = await fetch(`${API_BASE}/projects/${projectId}/dashboard`);
    return res.json();
  },

  // ── Graph ──
  async getGraph(projectId, types = []) {
    const params = types.length ? `?types=${types.join('&types=')}` : '';
    const res = await fetch(`${API_BASE}/graph/${projectId}${params}`);
    if (!res.ok) throw new Error('Failed to fetch graph data');
    return res.json();
  },

  async getNodeDetail(nodeId) {
    const res = await fetch(`${API_BASE}/graph/node/${nodeId}`);
    return res.json();
  },

  async updateNodeStatus(nodeId, status) {
    const res = await fetch(`${API_BASE}/graph/node/${nodeId}/status`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ status }),
    });
    return res.json();
  },

  async searchNodes(projectId, query) {
    const res = await fetch(`${API_BASE}/graph/${projectId}/search?q=${encodeURIComponent(query)}`);
    return res.json();
  },

  async getMermaid(projectId, view = 'full') {
    const res = await fetch(`${API_BASE}/graph/${projectId}/mermaid?view=${view}`);
    return res.json();
  },

  async getImpact(nodeId) {
    const res = await fetch(`${API_BASE}/graph/impact/${nodeId}`);
    return res.json();
  },

  async clearGraph(projectId) {
    const res = await fetch(`${API_BASE}/graph/${projectId}`, { method: 'DELETE' });
    if (!res.ok) throw new Error('Failed to clear graph');
    return res.json();
  },

  async deleteNode(nodeId) {
    const res = await fetch(`${API_BASE}/graph/node/${nodeId}`, { method: 'DELETE' });
    if (!res.ok) throw new Error('Failed to delete node');
    return res.json();
  },

  async updateNodeName(nodeId, name) {
    const res = await fetch(`${API_BASE}/graph/node/${nodeId}/name`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name }),
    });
    if (!res.ok) throw new Error('Failed to update node name');
    return res.json();
  },

  async updateNodeDescription(nodeId, description) {
    const res = await fetch(`${API_BASE}/graph/node/${nodeId}/description`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ description }),
    });
    if (!res.ok) throw new Error('Failed to update node description');
    return res.json();
  },

  async updateEdgeType(edgeId, type) {
    const res = await fetch(`${API_BASE}/graph/edge/${edgeId}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ type }),
    });
    if (!res.ok) throw new Error('Failed to update edge');
    return res.json();
  },

  async createEdge(sourceId, targetId, type) {
    const res = await fetch(`${API_BASE}/graph/edge`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ sourceId, targetId, type }),
    });
    if (!res.ok) throw new Error('Failed to create edge');
    return res.json();
  },

  async deleteEdge(edgeId) {
    const res = await fetch(`${API_BASE}/graph/edge/${edgeId}`, { method: 'DELETE' });
    if (!res.ok) throw new Error('Failed to delete edge');
    return res.json();
  },

  uploadDocument(file, projectId, documentType, generateTestCases, onProgress) {
    return new Promise((resolve, reject) => {
      const formData = new FormData();
      formData.append('file', file);
      formData.append('projectId', projectId);
      if (documentType) {
        formData.append('documentType', documentType);
      }
      if (generateTestCases) {
        formData.append('generateTestCases', 'true');
      }

      fetch(`${API_BASE}/documents/upload`, {
        method: 'POST',
        body: formData,
      }).then(response => {
        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        let finalData = { success: true };

        function read() {
          reader.read().then(({ done, value }) => {
            if (done) {
              resolve(finalData);
              return;
            }
            buffer += decoder.decode(value, { stream: true });
            const lines = buffer.split('\n');
            buffer = lines.pop();

            for (const line of lines) {
              if (line.startsWith('data:')) {
                try {
                  const data = JSON.parse(line.slice(5));
                  if (data.stage === 'COMPLETED') {
                    finalData = { success: true, ...data };
                  }
                  if (onProgress) onProgress(data);
                } catch (e) { /* skip malformed */ }
              }
            }
            read();
          });
        }
        read();
      }).catch(reject);
    });
  },

  async uploadDocumentSync(file, projectId, documentType, generateTestCases) {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('projectId', projectId);
    if (documentType) {
      formData.append('documentType', documentType);
    }
    if (generateTestCases) {
      formData.append('generateTestCases', 'true');
    }
    const res = await fetch(`${API_BASE}/documents/upload-sync`, {
      method: 'POST',
      body: formData,
    });
    return res.json();
  },

  async getProjectDocuments(projectId) {
    const res = await fetch(`${API_BASE}/documents/project/${projectId}`);
    if (!res.ok) throw new Error('Failed to fetch project documents');
    return res.json();
  },

  async deleteDocument(projectId, documentId) {
    const res = await fetch(`${API_BASE}/documents/${projectId}/${documentId}`, {
      method: 'DELETE',
    });
    if (!res.ok) throw new Error('Failed to delete document');
    return res.json();
  },

  // ── Chat ──
  async chat(question, projectId) {
    const res = await fetch(`${API_BASE}/chat`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question, projectId }),
    });
    return res.json();
  },

  // ── Jira ──
  async syncJira(projectId) {
    const res = await fetch(`${API_BASE}/jira/sync?projectId=${encodeURIComponent(projectId)}`, {
      method: 'POST',
    });
    return res.json();
  },

  async getJiraGaps(projectId) {
    const res = await fetch(`${API_BASE}/jira/gaps?projectId=${encodeURIComponent(projectId)}`);
    return res.json();
  },

  // ── Source Code ──
  async scanCommits(projectId) {
    const res = await fetch(`${API_BASE}/source/scan-commits?projectId=${encodeURIComponent(projectId)}`, {
      method: 'POST',
    });
    return res.json();
  },

  async scanCode(projectId) {
    const res = await fetch(`${API_BASE}/source/scan-code?projectId=${encodeURIComponent(projectId)}`, {
      method: 'POST',
    });
    return res.json();
  },

  // ── Analysis ──
  async getCoverage(projectId) {
    const res = await fetch(`${API_BASE}/analysis/coverage?projectId=${encodeURIComponent(projectId)}`);
    return res.json();
  },

  async getConflicts(projectId) {
    const res = await fetch(`${API_BASE}/analysis/conflicts?projectId=${encodeURIComponent(projectId)}`);
    return res.json();
  },

  async getAnalysisImpact(nodeId) {
    const res = await fetch(`${API_BASE}/analysis/impact/${encodeURIComponent(nodeId)}`);
    return res.json();
  },

  // ── LLM Settings ──
  async getLlmConfig() {
    const res = await fetch(`${API_BASE}/llm/config`);
    if (!res.ok) throw new Error('Failed to fetch LLM config');
    return res.json();
  },

  async updateLlmConfig(config) {
    const res = await fetch(`${API_BASE}/llm/config`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(config),
    });
    return res.json();
  },

  async getLlmProviders() {
    const res = await fetch(`${API_BASE}/llm/providers`);
    if (!res.ok) throw new Error('Failed to fetch providers');
    return res.json();
  },

  async testLlmConnection(config) {
    const res = await fetch(`${API_BASE}/llm/test`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(config),
    });
    return res.json();
  },
};

export default api;
