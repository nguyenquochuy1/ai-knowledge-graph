import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import api from '../services/api';

const NODE_TYPE_ICONS = {
  DOCUMENT: '📄', SCREEN: '🖥️', REQUIREMENT: '📋', API: '🔌',
  SERVICE: '⚙️', DATABASE: '🗄️', TABLE: '📊', TEST_CASE: '🧪',
  JIRA_TASK: '🎫', JIRA_STORY: '📖', JIRA_BUG: '🐛', JIRA_EPIC: '🏔️',
  PROJECT: '📁', BUSINESS_RULE: '📏', USER: '👤',
  SOURCE_FILE: '📝', CLASS: '🏗️', METHOD: '🔧', GIT_COMMIT: '📌',
  ACTION: '📦',
};

const STAT_COLORS = {
  DOCUMENT: '#94a3b8', SCREEN: '#38bdf8', REQUIREMENT: '#34d399',
  API: '#fb923c', SERVICE: '#a78bfa', DATABASE: '#f472b6',
  TABLE: '#f472b6', TEST_CASE: '#f87171', JIRA_TASK: '#60a5fa',
  ACTION: '#a3e635',
};

export default function DashboardPage({ project }) {
  const { t } = useTranslation();
  const [dashboard, setDashboard] = useState(null);
  const [documents, setDocuments] = useState([]);
  const [loading, setLoading] = useState(false);

  // Settings State
  const [editingSettings, setEditingSettings] = useState(false);
  const [settingsForm, setSettingsForm] = useState({
    jiraHost: '',
    jiraToken: '',
    gitRepoUrl: ''
  });

  useEffect(() => {
    if (project) {
      setSettingsForm({
        jiraHost: project.jiraHost || '',
        jiraToken: project.jiraToken || '',
        gitRepoUrl: project.gitRepoUrl || ''
      });
    }
  }, [project]);

  useEffect(() => {
    if (project?.id || project?.businessId || project?.projectId) {
      loadDashboard();
    }
  }, [project]);

  const loadDashboard = async () => {
    setLoading(true);
    try {
      const id = project.id || project.businessId || project.projectId;
      const data = await api.getDashboard(id);
      setDashboard(data);

      const docs = await api.getProjectDocuments(id);
      setDocuments(docs);
    } catch (e) {
      console.warn('Dashboard not available:', e.message);
    }
    setLoading(false);
  };

  const handleSaveSettings = async () => {
    try {
      const id = project.id || project.businessId || project.projectId;
      const updated = await api.updateProject(id, settingsForm.jiraHost, settingsForm.jiraToken, settingsForm.gitRepoUrl);
      project.jiraHost = updated.jiraHost;
      project.jiraToken = updated.jiraToken;
      project.gitRepoUrl = updated.gitRepoUrl;
      setEditingSettings(false);
      alert('Project settings saved successfully');
    } catch (e) {
      alert('Failed to save settings: ' + e.message);
    }
  };

  const handleDeleteDocument = async (documentId) => {
    if (!window.confirm('Are you sure you want to delete this document?')) return;
    try {
      const id = project.id || project.businessId || project.projectId;
      await api.deleteDocument(id, documentId);
      setDocuments(documents.filter(doc => doc.id !== documentId));
    } catch (e) {
      alert('Failed to delete document: ' + e.message);
    }
  };

  if (!project) {
    return (
      <>
        <div className="page-header">
          <h1 className="page-title">{t('nav.dashboard')}</h1>
        </div>
        <div className="page-body">
          <div className="empty-state">
            <div className="empty-state-icon">🧠</div>
            <div className="empty-state-title">Welcome to AI Knowledge Graph</div>
            <div className="empty-state-text">
              Create a project to get started. Upload your customer documents,
              connect Jira, and let AI build your project knowledge graph.
            </div>
          </div>
        </div>
      </>
    );
  }

  const nodeCounts = dashboard?.nodeCounts || {};
  const aiIssues = dashboard?.aiIssues || [];

  return (
    <>
      <div className="page-header">
        <h1 className="page-title">📊 {t('nav.dashboard')}</h1>
        <span className="badge badge-blue">{project.name}</span>
      </div>
      <div className="page-body">
        {/* Node Count Stats */}
        <div className="stat-grid">
          {(() => {
            const defaultTypes = ['DOCUMENT', 'SCREEN', 'REQUIREMENT', 'API', 'SERVICE', 'TEST_CASE'];
            const allTypes = Array.from(new Set([...defaultTypes, ...Object.keys(nodeCounts)]))
              .filter(type => type !== 'PROJECT'); // Hide PROJECT node count from entity stats grid

            return allTypes.map((type) => {
              const count = nodeCounts[type] || 0;
              return (
                <div
                  key={type}
                  className="stat-card"
                  style={{ '--stat-color': STAT_COLORS[type] || '#94a3b8' }}
                >
                  <div className="stat-icon">{NODE_TYPE_ICONS[type] || '📦'}</div>
                  <div className="stat-label">{t(`type.${type}`, { defaultValue: type.replace(/_/g, ' ') })}</div>
                  <div className="stat-value" style={{ color: STAT_COLORS[type] || '#94a3b8' }}>
                    {count.toLocaleString()}
                  </div>
                </div>
              );
            });
          })()}
        </div>

        {/* AI Issues */}
        <div className="card">
          <div className="card-title">
            ⚠️ AI Issues & Insights
          </div>
          {aiIssues.length > 0 ? (
            aiIssues.map((issue, i) => (
              <div key={i} className={`issue-item ${issue.type}`}>
                <span style={{ fontSize: 18 }}>
                  {issue.type === 'LOW_CONFIDENCE' ? '⚡' :
                    issue.type === 'PENDING_REVIEW' ? '👁️' :
                      issue.type === 'UNMAPPED_REQUIREMENT' ? '❌' : '⚠️'}
                </span>
                <div>
                  <div style={{ fontWeight: 500, fontSize: 14 }}>{issue.message}</div>
                  {issue.nodeBusinessId && (
                    <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 4 }}>
                      Node: {issue.nodeBusinessId}
                      {issue.confidence > 0 && ` · Confidence: ${Math.round(issue.confidence * 100)}%`}
                    </div>
                  )}
                </div>
              </div>
            ))
          ) : (
            <div style={{ color: 'var(--text-muted)', fontSize: 14, padding: 16, textAlign: 'center' }}>
              {Object.keys(nodeCounts).length === 0
                ? '📤 Upload a document to start building the knowledge graph'
                : '✅ No issues detected'}
            </div>
          )}
        </div>

        {/* Uploaded Documents */}
        <div className="card" style={{ marginTop: 16 }}>
          <div className="card-title">📄 Uploaded Documents</div>
          {documents.length > 0 ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {documents.map((doc) => (
                <div key={doc.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '12px', background: 'var(--bg-glass)', borderRadius: '8px' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                    <span style={{ fontSize: 24 }}>📄</span>
                    <div>
                      <div style={{ fontWeight: 500 }}>{doc.filename}</div>
                      <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                        Uploaded at: {new Date(doc.createdAt).toLocaleString()}
                      </div>
                    </div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                    <span className={`badge ${doc.status === 'COMPLETED' ? 'badge-blue' : doc.status === 'FAILED' ? 'badge-red' : 'badge-green'}`}>
                      {doc.status}
                    </span>
                    <button 
                      onClick={() => handleDeleteDocument(doc.id)}
                      style={{ background: 'none', border: 'none', cursor: 'pointer', fontSize: 16 }}
                      title="Delete document"
                    >
                      🗑️
                    </button>
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <div style={{ color: 'var(--text-muted)', fontSize: 14, padding: 16, textAlign: 'center' }}>
              No documents uploaded yet.
            </div>
          )}
        </div>

        {/* Project Settings */}
        <div className="card" style={{ marginTop: 16 }}>
          <div className="card-title" style={{ display: 'flex', justifyContent: 'space-between' }}>
            <span>⚙️ Project Settings</span>
            <button className="btn btn-secondary btn-sm" onClick={() => setEditingSettings(!editingSettings)}>
              {editingSettings ? 'Cancel' : 'Edit'}
            </button>
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12, padding: 8 }}>
            <div>
              <div style={{ fontSize: 12, color: 'var(--text-muted)', marginBottom: 4 }}>Jira Host URL</div>
              {editingSettings ? (
                <input
                  className="input"
                  name="edit_project_jira_host"
                  value={settingsForm.jiraHost}
                  onChange={e => setSettingsForm({ ...settingsForm, jiraHost: e.target.value })}
                  placeholder="e.g. https://your-domain.atlassian.net"
                  autoComplete="off"
                  style={{ width: '100%' }}
                />
              ) : (
                <div style={{ fontSize: 14 }}>{project.jiraHost || <span style={{ color: 'var(--text-muted)' }}>Not configured</span>}</div>
              )}
            </div>
            <div>
              <div style={{ fontSize: 12, color: 'var(--text-muted)', marginBottom: 4 }}>Jira Personal Access Token</div>
              {editingSettings ? (
                <input
                  className="input"
                  name="edit_project_jira_token"
                  type="password"
                  value={settingsForm.jiraToken}
                  onChange={e => setSettingsForm({ ...settingsForm, jiraToken: e.target.value })}
                  placeholder="Enter token to update"
                  autoComplete="new-password"
                  style={{ width: '100%' }}
                />
              ) : (
                <div style={{ fontSize: 14 }}>{project.jiraToken ? '••••••••' : <span style={{ color: 'var(--text-muted)' }}>Not configured</span>}</div>
              )}
            </div>
            <div>
              <div style={{ fontSize: 12, color: 'var(--text-muted)', marginBottom: 4 }}>Git Repository URL</div>
              {editingSettings ? (
                <input
                  className="input"
                  name="edit_project_git_repo"
                  value={settingsForm.gitRepoUrl}
                  onChange={e => setSettingsForm({ ...settingsForm, gitRepoUrl: e.target.value })}
                  placeholder="e.g. https://github.com/user/repo.git"
                  autoComplete="off"
                  style={{ width: '100%' }}
                />
              ) : (
                <div style={{ fontSize: 14 }}>{project.gitRepoUrl || <span style={{ color: 'var(--text-muted)' }}>Not configured</span>}</div>
              )}
            </div>

            {editingSettings && (
              <div style={{ marginTop: 8 }}>
                <button className="btn btn-primary" onClick={handleSaveSettings}>Save Settings</button>
              </div>
            )}
          </div>
        </div>

        {/* Quick Actions */}
        <div className="card" style={{ marginTop: 16 }}>
          <div className="card-title">🚀 Quick Actions</div>
          <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
            <Link to="/upload" className="btn btn-primary">📄 Upload Document</Link>
            <Link to="/graph" className="btn btn-secondary">🕸️ View Graph</Link>
            <Link to="/chat" className="btn btn-secondary">💬 Ask AI</Link>
          </div>
        </div>
      </div>
    </>
  );
}
