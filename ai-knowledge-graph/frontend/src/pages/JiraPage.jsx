import React, { useEffect, useState } from "react";
import "./JiraPage.css"; 
import { useTasks } from "../TasksContext";

export default function JiraPage({ project }) {
  const [gaps, setGaps] = useState([]);
  const { isSyncingJira, triggerJiraSync } = useTasks();

  const projectId = project?.id || project?.businessId || project?.projectId;

  const loadData = async () => {
    if (!projectId) return;
    try {
      const gapsRes = await fetch(`/api/jira/gaps?projectId=${encodeURIComponent(projectId)}`);
      if (gapsRes.ok) {
        const gapsData = await gapsRes.json();
        setGaps(gapsData);
      }
    } catch (e) {
      console.error("Failed to load gaps", e);
    }
  };

  const handleSync = () => {
    triggerJiraSync(project, loadData);
  };

  useEffect(() => { loadData(); }, [projectId]);

  if (!project) {
    return (
      <div className="jira-page">
        <p>Please select a project first.</p>
      </div>
    );
  }

  return (
    <div className="jira-page">
      <header className="jira-header">
        <h1>Jira Integration</h1>
        <button className="sync-btn" onClick={handleSync} disabled={isSyncingJira}>
          {isSyncingJira ? "Syncing..." : "Sync Jira ↻"}
        </button>
      </header>

      <section className="gaps">
        <h2>Detected Gaps & Matches</h2>
        {gaps.length === 0 ? (
          <p>No gaps detected. Everything looks matched.</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Type</th>
                <th>Requirement</th>
                <th>Description</th>
                <th>Confidence</th>
              </tr>
            </thead>
            <tbody>
              {gaps.map((g, idx) => (
                <tr key={idx}>
                  <td><span className={`badge ${g.type.toLowerCase()}`}>{g.type}</span></td>
                  <td>{g.referenceId}</td>
                  <td>{g.description}</td>
                  <td>
                    <div className="conf-bar">
                      <div 
                        className={`conf-fill ${g.confidence > 0.8 ? 'high' : 'low'}`} 
                        style={{width: `${g.confidence * 100}%`}}>
                      </div>
                      <span>{(g.confidence * 100).toFixed(0)}%</span>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </div>
  );
}

