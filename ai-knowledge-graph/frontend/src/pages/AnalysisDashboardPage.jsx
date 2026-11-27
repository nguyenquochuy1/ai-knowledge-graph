import React, { useEffect } from "react";
import "./AnalysisDashboardPage.css";
import { useTasks } from "../TasksContext";

export default function AnalysisDashboardPage({ project }) {
  const {
    coverage,
    conflicts,
    impactNodeId,
    setImpactNodeId,
    impactedNodes,
    isAnalyzing: loading,
    loadAnalysis,
    runImpactAnalysis
  } = useTasks();

  useEffect(() => {
    if (project) {
      loadAnalysis(project);
    }
  }, [project]);

  return (
    <div className="analysis-page">
      <header className="analysis-header">
        <h1>Advanced AI Analytics</h1>
      </header>
      
      <div className="grid">
        {/* Coverage Panel */}
        <section className="panel coverage-panel">
          <h2>Traceability Coverage</h2>
          {coverage ? (
            <div className="metrics">
              <div className="metric">
                <span className="value">{(coverage.requirementJiraCoverage * 100).toFixed(0)}%</span>
                <span className="label">Reqs mapped to Jira</span>
              </div>
              <div className="metric">
                <span className="value">{(coverage.jiraCodeCoverage * 100).toFixed(0)}%</span>
                <span className="label">Jira mapped to Code</span>
              </div>
            </div>
          ) : (
            <p>Loading coverage...</p>
          )}
        </section>

        {/* Impact Analysis Panel */}
        <section className="panel impact-panel">
          <h2>Impact Analysis</h2>
          <div className="impact-form">
            <input 
              type="text" 
              placeholder="Enter Node ID (e.g. METHOD-LoginService.login)" 
              value={impactNodeId} 
              onChange={e => setImpactNodeId(e.target.value)}
              className="input"
            />
            <button className="btn btn-primary" onClick={runImpactAnalysis} disabled={loading}>
              {loading ? "Analyzing..." : "Analyze Impact"}
            </button>
          </div>
          {impactedNodes.length > 0 && (
            <ul className="impact-list">
              {impactedNodes.map(n => (
                <li key={n.id}>
                  <span className={`badge ${n.type.toLowerCase()}`}>{n.type}</span>
                  <strong>{n.name}</strong> ({n.businessId})
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      {/* Conflicts Panel */}
      <section className="panel conflicts-panel mt-4">
        <h2>AI Conflict Detection</h2>
        {conflicts.length === 0 ? (
          <p>No conflicts detected in requirements.</p>
        ) : (
          <ul className="conflict-list">
            {conflicts.map((c, i) => (
              <li key={i} className="conflict-item">
                <strong>{c.referenceId}</strong>
                <p>{c.description}</p>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
