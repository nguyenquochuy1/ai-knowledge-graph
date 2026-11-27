import React, { useState } from "react";
import "./SourceCodePage.css";
import { useTasks } from "../TasksContext";

export default function SourceCodePage({ project }) {
  const { 
    isScanningCommits, 
    isScanningCode, 
    sourceMessage, 
    triggerScanCommits, 
    triggerScanCode 
  } = useTasks();

  const scanCommits = () => {
    triggerScanCommits(project);
  };

  const scanCode = () => {
    triggerScanCode(project);
  };

  return (
    <div className="source-page">
      <header className="source-header">
        <h1>Source Code & Git Integration</h1>
        <div className="actions">
          <button className="btn btn-primary" onClick={scanCommits} disabled={isScanningCommits || !project}>
            {isScanningCommits ? "Scanning Commits..." : "Scan Git History"}
          </button>
          <button className="btn btn-secondary" onClick={scanCode} disabled={isScanningCode || !project}>
            {isScanningCode ? "Parsing AST..." : "Parse Source Code"}
          </button>
        </div>
      </header>
      
      {sourceMessage && <div className="status-message">{sourceMessage}</div>}

      <section className="info-panel">
        <h2>How it works</h2>
        <p>1. <strong>Scan Git History:</strong> Clones the repository and extracts all commits. If a commit message contains a Jira Key (e.g., PROJ-123), it automatically links the commit to that Jira Issue in the Knowledge Graph.</p>
        <p>2. <strong>Parse Java AST:</strong> Scans the downloaded repository for `.java` files. Uses JavaParser to extract Classes and Methods and links them structurally (Method BELONGS_TO Class, Class DEFINED_IN File).</p>
      </section>
    </div>
  );
}
