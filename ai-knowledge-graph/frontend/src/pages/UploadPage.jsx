import { useState, useRef } from 'react';
import { Link } from 'react-router-dom';
import { useUpload } from '../UploadContext';

export default function UploadPage({ project }) {
  const {
    uploading,
    progress,
    result,
    documentType,
    setDocumentType,
    generateTestCases,
    setGenerateTestCases,
    startUpload,
    clearUploadState
  } = useUpload();
  
  const fileInputRef = useRef(null);
  const [dragging, setDragging] = useState(false);

  const handleFile = (file) => {
    if (!project) {
      alert('Please create or select a project first.');
      return;
    }
    startUpload(file, project);
  };

  const handleDrop = (e) => {
    e.preventDefault();
    setDragging(false);
    const file = e.dataTransfer.files[0];
    if (file) handleFile(file);
  };

  const handleFileInput = (e) => {
    const file = e.target.files[0];
    if (file) handleFile(file);
  };

  if (!project) {
    return (
      <>
        <div className="page-header"><h1 className="page-title">Upload Documents</h1></div>
        <div className="page-body">
          <div className="empty-state">
            <div className="empty-state-icon">📄</div>
            <div className="empty-state-title">No project selected</div>
            <div className="empty-state-text">Create or select a project first, then upload documents.</div>
          </div>
        </div>
      </>
    );
  }

  return (
    <>
      <div className="page-header">
        <h1 className="page-title">📄 Upload Documents</h1>
        <span className="badge badge-blue">{project.name}</span>
      </div>
      <div className="page-body">
        {/* Document Type Hinting */}
        <div className="card" style={{ marginBottom: 24 }}>
          <div className="card-title">Document Type</div>
          <div style={{ marginBottom: 8, fontSize: 13, color: 'var(--text-secondary)' }}>
            Help the AI extract the right information by categorizing this document:
          </div>
          <select 
            value={documentType}
            onChange={e => setDocumentType(e.target.value)}
            disabled={uploading}
            style={{ 
              padding: '8px 12px', 
              borderRadius: 6, 
              background: 'var(--bg-card)', 
              color: 'var(--text-primary)', 
              border: '1px solid var(--border-color)',
              width: '100%',
              maxWidth: 400
            }}
          >
            <option value="GENERAL">Auto-detect (General)</option>
            <option value="SCREEN_DESIGN">Screen Design Spec (UI, Layouts, Rules)</option>
            <option value="REQUIREMENT_SPEC">Requirement / Feature Spec</option>
            <option value="API_SPEC">API Specification</option>
            <option value="DATABASE_SCHEMA">Database Schema</option>
            <option value="TEST_SPEC">Test Cases / QA Scenarios</option>
          </select>
          
          <div style={{ marginTop: 16, display: 'flex', alignItems: 'center', gap: 8 }}>
            <input 
              type="checkbox" 
              id="generateTestCases" 
              checked={generateTestCases}
              onChange={e => setGenerateTestCases(e.target.checked)}
              disabled={uploading}
              style={{ width: 16, height: 16, cursor: 'pointer' }}
            />
            <label htmlFor="generateTestCases" style={{ cursor: 'pointer', fontSize: 14, color: 'var(--text-primary)' }}>
              🪄 Generate Test Cases / QA Scenarios automatically from this document
            </label>
          </div>
        </div>

        {/* Upload Zone */}
        <div
          className={`upload-zone ${dragging ? 'dragging' : ''}`}
          onDragOver={(e) => { e.preventDefault(); setDragging(true); }}
          onDragLeave={() => setDragging(false)}
          onDrop={handleDrop}
          onClick={() => fileInputRef.current?.click()}
        >
          <div className="upload-zone-icon">{uploading ? '⏳' : '📤'}</div>
          <div className="upload-zone-text">
            {uploading ? 'Processing document...' : 'Drop your document here or click to browse'}
          </div>
          <div className="upload-zone-hint">
            Supports PDF, Word (.docx), Excel (.xlsx), and Text files
          </div>
          <input
            ref={fileInputRef}
            type="file"
            accept=".pdf,.docx,.xlsx,.xls,.txt,.md"
            style={{ display: 'none' }}
            onChange={handleFileInput}
          />
        </div>

        {/* Progress Steps */}
        {progress.length > 0 && (
          <div className="card" style={{ marginTop: 24 }}>
            <div className="card-title">
              {uploading && <div className="loading-spinner" style={{ width: 16, height: 16 }} />}
              Processing Progress
            </div>
            <div className="progress-steps">
              {progress.map((step, i) => (
                <div
                  key={i}
                  className={`progress-step ${
                    step.stage === 'COMPLETED' ? 'done' :
                    step.stage === 'ERROR' ? 'error' :
                    i === progress.length - 1 ? 'active' : 'done'
                  }`}
                >
                  <span className="progress-step-icon">
                    {step.stage === 'COMPLETED' ? '✅' :
                     step.stage === 'ERROR' ? '❌' :
                     i === progress.length - 1 ? '🔄' : '✓'}
                  </span>
                  {step.message}
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Result */}
        {result && (
          <div className="card" style={{ marginTop: 16 }}>
            {result.success ? (
              <div style={{ textAlign: 'center' }}>
                <div style={{ fontSize: 48, marginBottom: 12 }}>🎉</div>
                <div style={{ fontSize: 18, fontWeight: 600, color: 'var(--accent-green)' }}>
                  Document processed successfully!
                </div>
                {result.entitiesExtracted != null && (
                  <div style={{ marginTop: 12, color: 'var(--text-secondary)' }}>
                    Extracted <strong>{result.entitiesExtracted}</strong> entities and <strong>{result.relationshipsExtracted}</strong> relationships
                    {result.totalPages ? ` from ${result.totalPages} pages` : ''}.
                  </div>
                )}
                <div style={{ marginTop: 16, display: 'flex', gap: 12, justifyContent: 'center' }}>
                  <Link to="/graph" className="btn btn-primary">🕸️ View Graph</Link>
                  <Link to="/" className="btn btn-secondary">📊 Dashboard</Link>
                </div>
              </div>
            ) : (
              <div style={{ textAlign: 'center' }}>
                <div style={{ fontSize: 48, marginBottom: 12 }}>❌</div>
                <div style={{ fontSize: 18, fontWeight: 600, color: 'var(--accent-red)' }}>
                  Processing failed
                </div>
                <div style={{ marginTop: 8, color: 'var(--text-secondary)', fontSize: 14 }}>
                  {result.error}
                </div>
              </div>
            )}
          </div>
        )}

        {/* Supported formats */}
        <div className="card" style={{ marginTop: 24 }}>
          <div className="card-title">📋 Supported Document Types</div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(200px, 1fr))', gap: 12 }}>
            {[
              { ext: 'PDF', desc: 'Screen Spec, SRS, API Spec', icon: '📕' },
              { ext: 'Word (.docx)', desc: 'Requirements, Business Rules', icon: '📘' },
              { ext: 'Excel (.xlsx)', desc: 'DB Spec, Data Mapping', icon: '📗' },
              { ext: 'Text (.txt, .md)', desc: 'Plain text documents', icon: '📄' },
            ].map(item => (
              <div key={item.ext} style={{ padding: 12, borderRadius: 8, background: 'var(--bg-glass)', display: 'flex', gap: 10, alignItems: 'center' }}>
                <span style={{ fontSize: 24 }}>{item.icon}</span>
                <div>
                  <div style={{ fontWeight: 500, fontSize: 13 }}>{item.ext}</div>
                  <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>{item.desc}</div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </>
  );
}
