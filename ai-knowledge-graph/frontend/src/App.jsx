import { useState, useEffect, useRef, useCallback } from 'react';
import { BrowserRouter, Routes, Route, NavLink, useNavigate } from 'react-router-dom';
import DashboardPage from './pages/DashboardPage';
import GraphPage from './pages/GraphPage';
import UploadPage from './pages/UploadPage';
import ChatPage from './pages/ChatPage';
import JiraPage from './pages/JiraPage';
import SourceCodePage from './pages/SourceCodePage';
import AnalysisDashboardPage from './pages/AnalysisDashboardPage';
import SettingsPage from './pages/SettingsPage';
import LoginPage from './pages/LoginPage';
import api from './services/api';
import { useTranslation } from 'react-i18next';
import { UploadProvider } from './UploadContext';
import { TasksProvider } from './TasksContext';
import './index.css';

function AppContent() {
  const { t, i18n } = useTranslation();
  const [projects, setProjects] = useState([]);
  const [activeProject, setActiveProject] = useState(null);
  const [showNewProject, setShowNewProject] = useState(false);
  const [newProjectName, setNewProjectName] = useState('');
  const [newJiraHost, setNewJiraHost] = useState('');
  const [newJiraToken, setNewJiraToken] = useState('');
  const [newGitRepoUrl, setNewGitRepoUrl] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    loadProjects();
  }, []);

  const loadProjects = async () => {
    try {
      const data = await api.getProjects();
      setProjects(data);
      if (data.length > 0 && !activeProject) {
        setActiveProject(data[0]);
      }
    } catch (e) {
      console.warn('Backend not available yet:', e.message);
    }
  };

  const handleCreateProject = async () => {
    const trimmedName = newProjectName.trim();
    if (!trimmedName) {
      alert("Project Name cannot be empty.");
      return;
    }

    // Check for duplicate project names
    if (projects.some(p => p.name.toLowerCase() === trimmedName.toLowerCase())) {
      alert("A project with this name already exists. Please choose a different name.");
      return;
    }

    try {
      const project = await api.createProject(
        trimmedName,
        '',
        newJiraHost.trim(),
        newJiraToken.trim(),
        newGitRepoUrl.trim()
      );
      setProjects(prev => [...prev, project]);
      setActiveProject(project);
      setNewProjectName('');
      setNewJiraHost('');
      setNewJiraToken('');
      setNewGitRepoUrl('');
      setShowNewProject(false);
    } catch (e) {
      console.error('Failed to create project:', e);
    }
  };

  const handleDeleteProject = async (projectId) => {
    if (!window.confirm('Are you sure you want to delete this project? All associated data will be permanently removed.')) return;
    try {
      await api.deleteProject(projectId);
      const updatedProjects = projects.filter(p => (p.id || p.businessId) !== projectId);
      setProjects(updatedProjects);
      if (activeProject && (activeProject.id || activeProject.businessId) === projectId) {
        setActiveProject(updatedProjects.length > 0 ? updatedProjects[0] : null);
      }
    } catch (e) {
      console.error('Failed to delete project:', e);
      alert('Failed to delete project');
    }
  };

  return (
    <div className="app-layout">
      {/* Sidebar */}
      <aside className="sidebar">
        <div className="sidebar-logo">
          <div className="sidebar-logo-icon">🧠</div>
          <div className="sidebar-logo-text">AI Knowledge Graph</div>
        </div>

        <nav className="sidebar-nav">
          <div className="sidebar-section-label">{t('nav.label.navigation')}</div>

          <NavLink to="/" className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}>
            <span className="sidebar-link-icon">📊</span>
            {t('nav.dashboard')}
          </NavLink>

          <NavLink to="/graph" className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}>
            <span className="sidebar-link-icon">🕸️</span>
            {t('nav.graph')}
          </NavLink>

          <NavLink to="/upload" className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}>
            <span className="sidebar-link-icon">📄</span>
            {t('nav.upload')}
          </NavLink>

          <NavLink to="/chat" className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}>
            <span className="sidebar-link-icon">💬</span>
            {t('nav.chat')}
          </NavLink>

          <NavLink to="/jira" className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}>
            <span className="sidebar-link-icon">🔄</span>
            {t('nav.jira')}
          </NavLink>

          <NavLink to="/source" className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}>
            <span className="sidebar-link-icon">💻</span>
            {t('nav.sourceCode')}
          </NavLink>

          <NavLink to="/analysis" className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}>
            <span className="sidebar-link-icon">📈</span>
            {t('nav.analytics')}
          </NavLink>

          <NavLink to="/settings" className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}>
            <span className="sidebar-link-icon">⚙️</span>
            LLM Settings
          </NavLink>

          <div className="sidebar-section-label" style={{ marginTop: '16px' }}>{t('nav.label.language')}</div>
          <div style={{ display: 'flex', gap: '8px', padding: '0 12px', marginBottom: '16px' }}>
            <button className={`btn btn-sm ${i18n.language === 'vn' ? 'btn-primary' : 'btn-secondary'}`} onClick={() => i18n.changeLanguage('vn')}>VN</button>
            <button className={`btn btn-sm ${i18n.language === 'en' ? 'btn-primary' : 'btn-secondary'}`} onClick={() => i18n.changeLanguage('en')}>EN</button>
            <button className={`btn btn-sm ${i18n.language === 'ja' ? 'btn-primary' : 'btn-secondary'}`} onClick={() => i18n.changeLanguage('ja')}>JP</button>
          </div>

          <div className="sidebar-section-label" style={{ marginTop: '16px' }}>{t('nav.label.project')}</div>

          {activeProject && (
            <div className="sidebar-link" style={{ color: 'var(--accent-yellow)', cursor: 'default', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                <span className="sidebar-link-icon">📁</span>
                {activeProject.name}
              </div>
              <button
                className="btn btn-icon"
                style={{ padding: '2px', background: 'transparent', border: 'none', color: 'var(--text-muted)', fontSize: '14px', cursor: 'pointer' }}
                onClick={(e) => {
                  e.stopPropagation();
                  handleDeleteProject(activeProject.id || activeProject.businessId);
                }}
                title="Delete Project"
              >
                🗑️
              </button>
            </div>
          )}

          {projects.filter(p => p !== activeProject).map(p => (
            <div
              key={p.id || p.businessId}
              className="sidebar-link"
              onClick={() => setActiveProject(p)}
              style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}
            >
              <div>
                <span className="sidebar-link-icon">📁</span>
                {p.name}
              </div>
              <button
                className="btn btn-icon"
                style={{ padding: '2px', background: 'transparent', border: 'none', color: 'var(--text-muted)', fontSize: '14px', cursor: 'pointer' }}
                onClick={(e) => {
                  e.stopPropagation();
                  handleDeleteProject(p.id || p.businessId);
                }}
                title="Delete Project"
              >
                🗑️
              </button>
            </div>
          ))}

          {showNewProject ? (
            <div style={{ padding: '8px 12px', background: 'var(--bg-secondary)', borderRadius: '8px', margin: '0 8px' }}>
              <div style={{ fontSize: '12px', fontWeight: '600', marginBottom: '8px', color: 'var(--text-secondary)' }}>New Project</div>
              <input
                className="input"
                name="new_project_name_field"
                placeholder="Project Name *"
                value={newProjectName}
                onChange={e => setNewProjectName(e.target.value)}
                autoFocus
                autoComplete="off"
                style={{ marginBottom: '8px', width: '100%' }}
              />
              <input
                className="input"
                name="new_project_jira_host"
                placeholder="Jira Host URL (Optional)"
                value={newJiraHost}
                onChange={e => setNewJiraHost(e.target.value)}
                autoComplete="off"
                style={{ marginBottom: '8px', width: '100%', fontSize: '12px' }}
              />
              <input
                className="input"
                name="new_project_jira_token"
                type="password"
                placeholder="Jira Token (Optional)"
                value={newJiraToken}
                onChange={e => setNewJiraToken(e.target.value)}
                autoComplete="new-password"
                style={{ marginBottom: '8px', width: '100%', fontSize: '12px' }}
              />
              <input
                className="input"
                name="new_project_git_repo"
                placeholder="Git Repo URL (Optional)"
                value={newGitRepoUrl}
                onChange={e => setNewGitRepoUrl(e.target.value)}
                autoComplete="off"
                style={{ marginBottom: '8px', width: '100%', fontSize: '12px' }}
              />
              <div style={{ display: 'flex', gap: 8, marginTop: 4 }}>
                <button className="btn btn-primary btn-sm" onClick={handleCreateProject} style={{ flex: 1 }}>Create</button>
                <button className="btn btn-secondary btn-sm" onClick={() => setShowNewProject(false)} style={{ flex: 1 }}>Cancel</button>
              </div>
            </div>
          ) : (
            <div className="sidebar-link" onClick={() => setShowNewProject(true)}>
              <span className="sidebar-link-icon">➕</span>
              New Project
            </div>
          )}

          <div style={{ marginTop: 'auto', paddingTop: '1rem' }}>
            <div
              className="sidebar-link"
              style={{ color: '#ff4d4f' }}
              onClick={() => {
                localStorage.removeItem('jwtToken');
                window.location.reload();
              }}
            >
              <span className="sidebar-link-icon">🚪</span>
              Logout
            </div>
          </div>
        </nav>
      </aside>

      {/* Main Content */}
      <main className="main-content">
        <Routes>
          <Route path="/" element={<DashboardPage project={activeProject} />} />
          <Route path="/graph" element={<GraphPage project={activeProject} />} />
          <Route path="/upload" element={<UploadPage project={activeProject} />} />
          <Route path="/chat" element={<ChatPage project={activeProject} />} />
          <Route path="/jira" element={<JiraPage project={activeProject} />} />
          <Route path="/source" element={<SourceCodePage project={activeProject} />} />
          <Route path="/analysis" element={<AnalysisDashboardPage project={activeProject} />} />
          <Route path="/settings" element={<SettingsPage />} />
        </Routes>
      </main>
    </div>
  );
}

function App() {
  const [token, setToken] = useState(localStorage.getItem('jwtToken'));

  if (!token) {
    return <LoginPage onLogin={(t) => setToken(t)} />;
  }

  return (
    <BrowserRouter>
      <TasksProvider>
        <UploadProvider>
          <AppContent />
        </UploadProvider>
      </TasksProvider>
    </BrowserRouter>
  );
}

export default App;
