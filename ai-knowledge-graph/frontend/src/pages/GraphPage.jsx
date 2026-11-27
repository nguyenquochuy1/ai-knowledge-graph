import { useState, useEffect, useRef, useCallback } from 'react';
import { Network } from 'vis-network';
import { DataSet } from 'vis-data';
import api from '../services/api';

const NODE_COLORS = {
  SCREEN: { background: '#0c4a6e', border: '#38bdf8', font: '#38bdf8' },
  REQUIREMENT: { background: '#064e3b', border: '#34d399', font: '#34d399' },
  API: { background: '#7c2d12', border: '#fb923c', font: '#fb923c' },
  SERVICE: { background: '#4c1d95', border: '#a78bfa', font: '#a78bfa' },
  DATABASE: { background: '#831843', border: '#f472b6', font: '#f472b6' },
  TABLE: { background: '#9d174d', border: '#f9a8d4', font: '#f9a8d4' },
  JIRA_TASK: { background: '#1e3a5f', border: '#60a5fa', font: '#60a5fa' },
  JIRA_STORY: { background: '#1e3a5f', border: '#60a5fa', font: '#60a5fa' },
  JIRA_BUG: { background: '#7f1d1d', border: '#f87171', font: '#f87171' },
  TEST_CASE: { background: '#7f1d1d', border: '#f87171', font: '#f87171' },
  DOCUMENT: { background: '#1e293b', border: '#94a3b8', font: '#94a3b8' },
  PROJECT: { background: '#78350f', border: '#fbbf24', font: '#fbbf24' },
  ACTION: { background: '#3f6212', border: '#a3e635', font: '#a3e635' },
};

const NODE_SHAPES = {
  SCREEN: 'box', REQUIREMENT: 'diamond', API: 'hexagon',
  SERVICE: 'triangle', DATABASE: 'database', TABLE: 'box',
  JIRA_TASK: 'box', TEST_CASE: 'star', DOCUMENT: 'box', PROJECT: 'ellipse',
  ACTION: 'box',
};

const TYPE_LABELS = [
  'SCREEN', 'REQUIREMENT', 'API', 'SERVICE', 'DATABASE',
  'TABLE', 'TEST_CASE', 'DOCUMENT', 'JIRA_TASK', 'PROJECT', 'ACTION'
];

import { useTranslation } from 'react-i18next';

export default function GraphPage({ project }) {
  const { t, i18n } = useTranslation();
  const graphRef = useRef(null);
  const networkRef = useRef(null);
  const [graphData, setGraphData] = useState(null);
  const [activeFilters, setActiveFilters] = useState(new Set());
  const [selectedNode, setSelectedNode] = useState(null);
  const [nodeDetail, setNodeDetail] = useState(null);
  const [selectedEdge, setSelectedEdge] = useState(null);
  const [isEditingNode, setIsEditingNode] = useState(false);
  const [editNodeName, setEditNodeName] = useState('');
  
  const [activeTab, setActiveTab] = useState('OVERVIEW'); // OVERVIEW, SOURCE, CONNECTIONS
  const [isEditingDesc, setIsEditingDesc] = useState(false);
  const [editDesc, setEditDesc] = useState('');
  // Connection Mode State
  const [isConnectingFrom, setIsConnectingFrom] = useState(null);
  const isConnectingFromRef = useRef(null);
  const [showConnectModal, setShowConnectModal] = useState(false);
  const [connectTarget, setConnectTarget] = useState(null);
  const [connectType, setConnectType] = useState('RELATES');

  const [labelMode, setLabelMode] = useState('NAME_FIRST'); // 'NAME_FIRST' | 'NAME_ONLY' | 'ID_FIRST' | 'ID_ONLY'
  const [loading, setLoading] = useState(false);

  const getDisplayValue = (obj, field) => {
    if (!obj) return '';
    const lang = i18n.language;
    if (lang === 'en' && obj[`${field}En`]) return obj[`${field}En`];
    if (lang === 'ja' && obj[`${field}Ja`]) return obj[`${field}Ja`];
    return obj[field];
  };

  const formatNodeLabel = (n, mode) => {
    let rawName = getDisplayValue(n, 'name');

    const name = rawName || (n.label && typeof n.label === 'string' && n.label.includes('\n') ? n.label.split('\n')[1] : null);
    const busId = n.businessId || (n.label && typeof n.label === 'string' && n.label.includes('\n') ? n.label.split('\n')[0] : n.businessId);

    if (!name && !busId) return 'Unnamed';
    if (!name) return busId;
    if (!busId || name === busId) return name;

    switch (mode) {
      case 'NAME_ONLY': return name;
      case 'ID_ONLY': return busId;
      case 'ID_FIRST': return `${busId}\n${name}`;
      case 'NAME_FIRST':
      default: return `${name}\n(${busId})`;
    }
  };

  const loadGraph = useCallback(async () => {
    if (!project) return;
    setLoading(true);
    try {
      const id = project.id || project.businessId || project.projectId;
      const types = activeFilters.size > 0 ? [...activeFilters] : undefined;
      const data = await api.getGraph(id, types);
      setGraphData(data);
    } catch (e) {
      console.warn('Graph not available:', e.message);
    }
    setLoading(false);
  }, [project, activeFilters]);

  const handleClearGraph = async () => {
    if (!project) return;
    if (confirm('Are you sure you want to clear the ENTIRE graph for this project? This action cannot be undone.')) {
      setLoading(true);
      try {
        await api.clearGraph(project.id || project.businessId || project.projectId);
        await loadGraph();
        setSelectedNode(null);
        setSelectedEdge(null);
      } catch (e) {
        console.error('Failed to clear graph:', e);
      }
      setLoading(false);
    }
  };

  useEffect(() => { loadGraph(); }, [loadGraph]);

  useEffect(() => {
    if (!graphData || !graphRef.current) return;

    const nodes = new DataSet(graphData.nodes.map(n => {
      const colors = NODE_COLORS[n.type] || NODE_COLORS.DOCUMENT;
      return {
        id: n.id,
        label: formatNodeLabel(n, labelMode),
        shape: NODE_SHAPES[n.type] || 'dot',
        color: {
          background: colors.background,
          border: colors.border,
          highlight: { background: colors.background, border: '#fff' },
          hover: { background: colors.background, border: '#fff' },
        },
        font: { color: colors.font, size: n.type === 'DATABASE' ? 10 : 12, face: 'Inter' },
        borderWidth: 2,
        shadow: { enabled: true, color: colors.border + '40', size: 10 },
        widthConstraint: n.type === 'DATABASE' ? { maximum: 120 } : undefined,
        title: `${n.type}: ${getDisplayValue(n, 'name') || ''} (${n.businessId || ''})\nConfidence: ${Math.round(n.confidence * 100)}%\nStatus: ${n.status}`,
      };
    }));

    const edges = new DataSet(graphData.edges.map(e => ({
      id: e.id,
      from: e.from,
      to: e.to,
      label: e.trigger || e.label || '',
      arrows: 'to',
      color: {
        color: 'rgba(148, 163, 184, 0.3)',
        highlight: '#38bdf8',
        hover: '#38bdf8',
      },
      font: { color: '#64748b', size: 10, face: 'Inter', align: 'top' },
      smooth: { type: 'curvedCW', roundness: 0.2 },
      width: 1.5,
      dashes: e.status === 'AI_SUGGESTED' ? [5, 5] : false,
    })));

    const options = {
      physics: {
        solver: 'forceAtlas2Based',
        forceAtlas2Based: { gravitationalConstant: -80, springLength: 150, damping: 0.5 },
        stabilization: { iterations: 100 },
      },
      interaction: {
        hover: true,
        tooltipDelay: 200,
        zoomView: true,
        dragView: true,
      },
      nodes: { borderWidthSelected: 3 },
      edges: { selectionWidth: 2 },
      layout: { improvedLayout: true },
    };

    if (networkRef.current) {
      networkRef.current.destroy();
    }

    const network = new Network(graphRef.current, { nodes, edges }, options);
    networkRef.current = network;

    network.on('click', async (params) => {
      if (params.nodes.length > 0) {
        const nodeId = params.nodes[0];

        // If in Connection Mode
        if (isConnectingFromRef.current) {
          if (nodeId === isConnectingFromRef.current.id) return; // Ignore if clicking the same node
          const targetNode = graphData?.nodes?.find(n => n.id === nodeId);
          setConnectTarget(targetNode || { id: nodeId, label: 'Unknown Node' });
          setShowConnectModal(true);
          return;
        }

        setSelectedNode(nodeId);
        setSelectedEdge(null);
        setIsEditingNode(false);
        try {
          const detail = await api.getNodeDetail(nodeId);
          setNodeDetail(detail);
        } catch (e) {
          console.warn('Could not load node detail:', e);
        }
      } else if (params.edges.length > 0) {
        const edgeId = params.edges[0];
        const edgeData = graphData?.edges?.find(e => e.id === edgeId);
        if (edgeData) {
          setSelectedEdge(edgeData);
          setSelectedNode(null);
          setNodeDetail(null);
        }
      } else {
        setSelectedNode(null);
        setNodeDetail(null);
        setSelectedEdge(null);
      }
    });

    return () => {
      if (networkRef.current) {
        networkRef.current.destroy();
        networkRef.current = null;
      }
    };
  }, [graphData, labelMode, i18n.language]);

  const toggleFilter = (type) => {
    setActiveFilters(prev => {
      const next = new Set(prev);
      if (next.has(type)) next.delete(type);
      else next.add(type);
      return next;
    });
  };

  const handleVerify = async (nodeId) => {
    await api.updateNodeStatus(nodeId, 'HUMAN_VERIFIED');
    const detail = await api.getNodeDetail(nodeId);
    setNodeDetail(detail);
  };

  const handleReject = async (nodeId) => {
    await api.updateNodeStatus(nodeId, 'REJECTED');
    const detail = await api.getNodeDetail(nodeId);
    setNodeDetail(detail);
  };

  const handleDeleteNode = async (nodeId) => {
    if (confirm('Delete this node? This will also remove any connected relationships.')) {
      setLoading(true);
      await api.deleteNode(nodeId);
      setSelectedNode(null);
      setNodeDetail(null);
      await loadGraph();
      setLoading(false);
    }
  };

  const handleUpdateNodeName = async () => {
    if (editNodeName.trim() && nodeDetail) {
      setLoading(true);
      await api.updateNodeName(nodeDetail.id, editNodeName);
      setIsEditingNode(false);
      const detail = await api.getNodeDetail(nodeDetail.id);
      setNodeDetail(detail);
      await loadGraph();
      setLoading(false);
    }
  };

  const handleUpdateNodeDescription = async () => {
    if (nodeDetail) {
      setLoading(true);
      await api.updateNodeDescription(nodeDetail.id, editDesc);
      setIsEditingDesc(false);
      const detail = await api.getNodeDetail(nodeDetail.id);
      setNodeDetail(detail);
      await loadGraph();
      setLoading(false);
    }
  };

  const handleDeleteEdge = async (edgeId) => {
    if (confirm('Delete this relationship?')) {
      setLoading(true);
      await api.deleteEdge(edgeId);
      setSelectedEdge(null);
      await loadGraph();
      setLoading(false);
    }
  };

  const handleUpdateEdgeType = async (e) => {
    const newType = e.target.value;
    setLoading(true);
    await api.updateEdgeType(selectedEdge.id, newType);
    setSelectedEdge(prev => ({ ...prev, relationshipType: newType, label: newType }));
    await loadGraph();
    setLoading(false);
  };

  const handleStartConnect = () => {
    isConnectingFromRef.current = { id: nodeDetail.id, name: nodeDetail.name };
    setIsConnectingFrom(isConnectingFromRef.current);
    setSelectedNode(null);
    setNodeDetail(null);
  };

  const handleCancelConnect = () => {
    isConnectingFromRef.current = null;
    setIsConnectingFrom(null);
    setShowConnectModal(false);
    setConnectTarget(null);
  };

  const handleConfirmConnect = async () => {
    if (!isConnectingFrom || !connectTarget) return;
    setLoading(true);
    try {
      await api.createEdge(isConnectingFrom.id, connectTarget.id, connectType);
      handleCancelConnect();
      await loadGraph();
    } catch (e) {
      console.error('Failed to create relationship:', e);
      alert('Failed to create relationship');
    }
    setLoading(false);
  };

  if (!project) {
    return (
      <>
        <div className="page-header"><h1 className="page-title">Knowledge Graph</h1></div>
        <div className="page-body">
          <div className="empty-state">
            <div className="empty-state-icon">🕸️</div>
            <div className="empty-state-title">No project selected</div>
            <div className="empty-state-text">Create or select a project to view its knowledge graph.</div>
          </div>
        </div>
      </>
    );
  }

  return (
    <>
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <h2 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: 12 }}>🕸️ {t('nav.graph')}</h2>
        <div style={{ display: 'flex', gap: 8 }}>
          <button className="btn btn-secondary btn-sm" onClick={handleClearGraph} style={{ color: 'var(--accent-red)', borderColor: 'var(--accent-red)' }}>🗑️ Clear Graph</button>
          <button className="btn btn-secondary btn-sm" onClick={loadGraph}>🔄 Refresh</button>
        </div>
      </div>
      <div className="page-body" style={{ display: 'flex', flexDirection: 'column', height: 'calc(100vh - 84px)', padding: '16px 24px' }}>
        {/* Filters */}
        <div className="filter-bar">
          {TYPE_LABELS.map(type => (
            <button
              key={type}
              className={`filter-chip ${activeFilters.has(type) ? 'active' : ''}`}
              style={{ '--chip-color': NODE_COLORS[type]?.border || '#94a3b8' }}
              onClick={() => toggleFilter(type)}
            >
              {t(`type.${type}`, { defaultValue: type.replace(/_/g, ' ') })}
            </button>
          ))}
          {activeFilters.size > 0 && (
            <button className="filter-chip" onClick={() => setActiveFilters(new Set())} style={{ color: 'var(--accent-red)' }}>
              ✕ Clear
            </button>
          )}

        </div>

        {/* Graph */}
        <div style={{ flex: 1, position: 'relative', minHeight: 0 }}>
          {/* Connection Banner */}
          {isConnectingFrom && (
            <div style={{ position: 'absolute', top: 16, left: '50%', transform: 'translateX(-50%)', background: 'var(--accent-blue)', color: 'white', padding: '8px 16px', borderRadius: 8, zIndex: 10, display: 'flex', alignItems: 'center', gap: 12, boxShadow: '0 4px 12px rgba(0,0,0,0.2)' }}>
              <span>Click another Node to connect from <strong>{isConnectingFrom.name}</strong></span>
              <button className="btn btn-secondary btn-sm" style={{ background: 'white', color: 'black', border: 'none' }} onClick={handleCancelConnect}>Cancel</button>
            </div>
          )}

          <div ref={graphRef} className="graph-container" style={{ height: '100%' }}>
            {loading && (
              <div className="loading-overlay">
                <div className="loading-spinner" />
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Node Detail Panel */}
      <div className={`detail-panel ${selectedNode ? 'open' : ''}`}>
        {nodeDetail && (
          <>
            <div className="detail-panel-header">
              <div>
                <span className={`node-tag ${nodeDetail.type}`}>{nodeDetail.type}</span>
                {isEditingNode ? (
                  <div style={{ marginTop: 8, display: 'flex', gap: 8 }}>
                    <input
                      type="text"
                      className="input"
                      style={{ flex: 1, padding: '4px 8px', fontSize: 16 }}
                      value={editNodeName}
                      onChange={(e) => setEditNodeName(e.target.value)}
                      onKeyDown={(e) => e.key === 'Enter' && handleUpdateNodeName()}
                    />
                    <button className="btn btn-primary btn-sm" onClick={handleUpdateNodeName}>Save</button>
                    <button className="btn btn-secondary btn-sm" onClick={() => setIsEditingNode(false)}>Cancel</button>
                  </div>
                ) : (
                  <h3 
                    style={{ marginTop: 8, fontSize: 18, fontWeight: 600, display: 'flex', alignItems: 'center', gap: 8, cursor: 'pointer' }}
                    onClick={() => { setEditNodeName(nodeDetail.name); setIsEditingNode(true); }}
                    title="Click to edit name"
                  >
                    {getDisplayValue(nodeDetail, 'name')}
                    <button className="btn btn-secondary btn-sm" style={{ padding: '2px 6px', color: 'var(--accent-blue)', borderColor: 'var(--accent-blue)', marginLeft: 'auto' }} onClick={(e) => { e.stopPropagation(); handleStartConnect(); }}>🔗 Connect to...</button>
                  </h3>
                )}
              </div>
              <button className="btn btn-secondary btn-sm" onClick={() => { setSelectedNode(null); setNodeDetail(null); }}>✕</button>
            </div>
            
            {/* Tabs Header */}
            <div style={{ display: 'flex', borderBottom: '1px solid var(--border)', padding: '0 16px' }}>
              <div style={{ padding: '12px 16px', cursor: 'pointer', borderBottom: activeTab === 'OVERVIEW' ? '2px solid var(--accent-blue)' : '2px solid transparent', color: activeTab === 'OVERVIEW' ? 'var(--accent-blue)' : 'var(--text-secondary)' }} onClick={() => setActiveTab('OVERVIEW')}>{t('detail.overview')}</div>
              <div style={{ padding: '12px 16px', cursor: 'pointer', borderBottom: activeTab === 'SOURCE' ? '2px solid var(--accent-blue)' : '2px solid transparent', color: activeTab === 'SOURCE' ? 'var(--accent-blue)' : 'var(--text-secondary)' }} onClick={() => setActiveTab('SOURCE')}>{t('detail.evidence')}</div>
              <div style={{ padding: '12px 16px', cursor: 'pointer', borderBottom: activeTab === 'CONNECTIONS' ? '2px solid var(--accent-blue)' : '2px solid transparent', color: activeTab === 'CONNECTIONS' ? 'var(--accent-blue)' : 'var(--text-secondary)' }} onClick={() => setActiveTab('CONNECTIONS')}>{t('detail.connections')}</div>
            </div>

            <div className="detail-panel-body" style={{ paddingTop: 16 }}>
              {activeTab === 'OVERVIEW' && (
                <>
                  <div className="detail-section">
                    <div className="detail-field">
                      <span className="detail-field-label">ID</span>
                      <span className="detail-field-value">{nodeDetail.businessId}</span>
                    </div>
                    <div className="detail-field">
                      <span className="detail-field-label">{t('detail.status')}</span>
                      <span className={`badge ${nodeDetail.status === 'HUMAN_VERIFIED' ? 'badge-green' :
                        nodeDetail.status === 'REJECTED' ? 'badge-red' :
                          nodeDetail.status === 'FACT' ? 'badge-blue' : 'badge-orange'
                        }`}>{nodeDetail.status}</span>
                    </div>
                    <div className="detail-field">
                      <span className="detail-field-label">{t('detail.confidence')}</span>
                      <div className="confidence-bar" style={{ flex: 1, marginLeft: 16 }}>
                        <div className="confidence-bar-track">
                          <div
                            className={`confidence-bar-fill ${nodeDetail.confidence >= 0.8 ? 'high' :
                              nodeDetail.confidence >= 0.5 ? 'medium' : 'low'
                              }`}
                            style={{ width: `${nodeDetail.confidence * 100}%` }}
                          />
                        </div>
                        <span className="confidence-value">{Math.round(nodeDetail.confidence * 100)}%</span>
                      </div>
                    </div>
                    
                    {nodeDetail.createdAt && (
                      <div className="detail-field">
                        <span className="detail-field-label">{t('detail.createdAt')}</span>
                        <span className="detail-field-value" style={{ fontSize: 13 }}>{new Date(nodeDetail.createdAt).toLocaleString()}</span>
                      </div>
                    )}
                    {nodeDetail.updatedAt && (
                      <div className="detail-field">
                        <span className="detail-field-label">{t('detail.updatedAt')}</span>
                        <span className="detail-field-value" style={{ fontSize: 13 }}>{new Date(nodeDetail.updatedAt).toLocaleString()}</span>
                      </div>
                    )}

                    <div style={{ marginTop: 16 }}>
                      <span className="detail-field-label" style={{ display: 'block', marginBottom: 8 }}>{t('detail.description')}</span>
                      {isEditingDesc ? (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                          <textarea
                            className="input"
                            style={{ width: '100%', minHeight: 80, padding: 8, fontSize: 14 }}
                            value={editDesc}
                            onChange={(e) => setEditDesc(e.target.value)}
                          />
                          <div style={{ display: 'flex', gap: 8, justifyContent: 'flex-end' }}>
                            <button className="btn btn-secondary btn-sm" onClick={() => setIsEditingDesc(false)}>Cancel</button>
                            <button className="btn btn-primary btn-sm" onClick={handleUpdateNodeDescription}>Save</button>
                          </div>
                        </div>
                      ) : (
                          <div 
                            style={{ fontSize: 14, color: 'var(--text-secondary)', padding: 8, background: 'var(--surface-hover)', borderRadius: 6, cursor: 'pointer', minHeight: 40 }}
                            onClick={() => { setEditDesc(nodeDetail.description || ''); setIsEditingDesc(true); }}
                            title="Click to edit description"
                          >
                            {getDisplayValue(nodeDetail, 'description') || <span style={{ fontStyle: 'italic', opacity: 0.5 }}>No description provided...</span>}
                          </div>
                        )}
                    </div>
                  </div>
                </>
              )}

              {activeTab === 'SOURCE' && (
                <>
                  <div className="detail-section">
                    {!nodeDetail.sourceEvidence?.document && !nodeDetail.sourceJiraKey ? (
                      <div style={{ color: 'var(--text-muted)', fontStyle: 'italic' }}>No source evidence available.</div>
                    ) : (
                      <>
                        {nodeDetail.sourceEvidence?.document && (
                          <>
                            <div className="detail-field">
                              <span className="detail-field-label">{t('detail.source.document')}</span>
                              <span className="detail-field-value">{nodeDetail.sourceEvidence.document}</span>
                            </div>
                            {nodeDetail.sourceEvidence.page && (
                              <div className="detail-field">
                                <span className="detail-field-label">{t('detail.source.page')}</span>
                                <span className="detail-field-value">{nodeDetail.sourceEvidence.page}</span>
                              </div>
                            )}
                          </>
                        )}
                      </>
                    )}
                  </div>
                </>
              )}

              {activeTab === 'CONNECTIONS' && (
                <>
                  <div className="detail-section">
                    {!nodeDetail.allRelated || nodeDetail.allRelated.length === 0 ? (
                      <div style={{ color: 'var(--text-muted)', fontStyle: 'italic' }}>No connections found.</div>
                    ) : (
                      <div className="related-list">
                        {nodeDetail.allRelated.map((rel, i) => (
                          <div key={i} className="related-item">
                            <span className={`node-tag ${rel.type}`} style={{ fontSize: 10, padding: '2px 6px' }}>
                              {rel.type}
                            </span>
                            <div style={{ flex: 1 }}>
                              <div style={{ fontWeight: 500 }}>
                                {rel.name || rel.businessId} {rel.businessId && rel.name ? `(${rel.businessId})` : ''}
                              </div>
                              <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                                {rel.relationshipType}
                                {rel.trigger && ` · ${rel.trigger}`}
                                {` · ${Math.round(rel.confidence * 100)}%`}
                              </div>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </>
              )}

              {/* Action Buttons */}
              <div className="detail-section" style={{ marginTop: 24, display: 'flex', gap: 8, borderTop: '1px solid var(--border)', paddingTop: 16 }}>
                {nodeDetail.status !== 'HUMAN_VERIFIED' && (
                  <button className="btn btn-primary" style={{ flex: 1 }} onClick={() => handleVerify(nodeDetail.id)}>
                    ✅ Verify
                  </button>
                )}
                {nodeDetail.status !== 'REJECTED' && (
                  <button className="btn btn-secondary" style={{ flex: 1 }} onClick={() => handleReject(nodeDetail.id)}>
                    ❌ Reject
                  </button>
                )}
                <button className="btn btn-secondary" style={{ flex: 1, color: 'var(--accent-red)', borderColor: 'var(--accent-red)' }} onClick={() => handleDeleteNode(nodeDetail.id)}>
                  🗑️ Delete
                </button>
              </div>
            </div>
          </>
        )}
      </div>

      {/* Edge Detail Panel */ }
      < div className = {`detail-panel ${selectedEdge ? 'open' : ''}`
}>
  { selectedEdge && (
    <>
      <div className="detail-panel-header">
        <div>
          <span className="node-tag" style={{ background: '#334155', color: '#cbd5e1' }}>RELATIONSHIP</span>
          <h3 style={{ marginTop: 8, fontSize: 18, fontWeight: 600 }}>{selectedEdge.relationshipType}</h3>
        </div>
        <button className="btn btn-secondary btn-sm" onClick={() => setSelectedEdge(null)}>✕</button>
      </div>
      <div className="detail-panel-body">
        <div className="detail-section">
          <div className="detail-section-title">Edit Relationship</div>
          <div className="detail-field" style={{ flexDirection: 'column', alignItems: 'stretch' }}>
            <span className="detail-field-label" style={{ marginBottom: 4 }}>Type</span>
            <select
              className="input"
              value={selectedEdge.relationshipType || 'RELATES'}
              onChange={handleUpdateEdgeType}
            >
              <option value="CALLS">CALLS</option>
              <option value="IMPLEMENTS">IMPLEMENTS</option>
              <option value="NAVIGATES_TO">NAVIGATES_TO</option>
              <option value="USES">USES</option>
              <option value="CONTAINS">CONTAINS</option>
              <option value="HAS_API">HAS_API</option>
              <option value="BELONGS_TO">BELONGS_TO</option>
              <option value="TESTED_BY">TESTED_BY</option>
              <option value="RELATES">RELATES</option>
            </select>
          </div>
          {selectedEdge.trigger && (
            <div className="detail-field">
              <span className="detail-field-label">Trigger</span>
              <span className="detail-field-value">{selectedEdge.trigger}</span>
            </div>
          )}
          <div className="detail-field">
            <span className="detail-field-label">Confidence</span>
            <span className="detail-field-value">{Math.round(selectedEdge.confidence * 100)}%</span>
          </div>
        </div>

        {/* Action Buttons */}
        <div className="detail-section" style={{ marginTop: 24, display: 'flex', gap: 8 }}>
          <button className="btn btn-secondary" style={{ flex: 1, color: 'var(--accent-red)', borderColor: 'var(--accent-red)' }} onClick={() => handleDeleteEdge(selectedEdge.id)}>
            🗑️ Delete Relationship
          </button>
        </div>
      </div>
    </>
  )}
      </div >

  {/* Connect Modal */ }
{
  showConnectModal && (
    <div style={{ position: 'fixed', top: 0, left: 0, right: 0, bottom: 0, background: 'rgba(0,0,0,0.6)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 9999 }}>
      <div style={{ background: 'var(--surface)', padding: 24, borderRadius: 12, width: 400, boxShadow: '0 8px 32px rgba(0,0,0,0.5)' }}>
        <h3 style={{ marginTop: 0, marginBottom: 16 }}>Create Relationship</h3>

        <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 16, color: 'var(--text-secondary)' }}>
          <div style={{ flex: 1, textAlign: 'right', fontWeight: 500, color: 'var(--text)' }}>{isConnectingFrom?.name}</div>
          <div style={{ color: 'var(--accent-blue)' }}>➔</div>
          <div style={{ flex: 1, fontWeight: 500, color: 'var(--text)' }}>{connectTarget?.label}</div>
        </div>

        <div style={{ marginBottom: 24 }}>
          <label style={{ display: 'block', marginBottom: 8, fontSize: 14, color: 'var(--text-secondary)' }}>Relationship Type</label>
          <select className="input" value={connectType} onChange={e => setConnectType(e.target.value)}>
            <option value="CALLS">CALLS</option>
            <option value="IMPLEMENTS">IMPLEMENTS</option>
            <option value="NAVIGATES_TO">NAVIGATES_TO</option>
            <option value="USES">USES</option>
            <option value="CONTAINS">CONTAINS</option>
            <option value="HAS_API">HAS_API</option>
            <option value="BELONGS_TO">BELONGS_TO</option>
            <option value="TESTED_BY">TESTED_BY</option>
            <option value="RELATES">RELATES</option>
          </select>
        </div>

        <div style={{ display: 'flex', gap: 12, justifyContent: 'flex-end' }}>
          <button className="btn btn-secondary" onClick={handleCancelConnect}>Cancel</button>
          <button className="btn btn-primary" onClick={handleConfirmConnect}>Create</button>
        </div>
      </div>
    </div>
  )
}
    </>
  );
}
