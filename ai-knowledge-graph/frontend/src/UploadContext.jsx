import React, { createContext, useContext, useState } from 'react';
import api from './services/api';

const UploadContext = createContext(null);

export const useUpload = () => {
  return useContext(UploadContext);
};

export const UploadProvider = ({ children }) => {
  const [uploading, setUploading] = useState(false);
  const [progress, setProgress] = useState([]);
  const [result, setResult] = useState(null);
  const [documentType, setDocumentType] = useState('GENERAL');
  const [generateTestCases, setGenerateTestCases] = useState(false);

  const startUpload = async (file, project) => {
    if (!project) return;
    setUploading(true);
    setProgress([]);
    setResult(null);

    const projectId = project.id || project.businessId || project.projectId;

    try {
      // Try SSE upload first
      const res = await api.uploadDocument(file, projectId, documentType, generateTestCases, (data) => {
        setProgress(prev => [...prev, data]);
      });
      setResult(res || { success: true });
    } catch (e) {
      // Fallback to sync upload
      try {
        const res = await api.uploadDocumentSync(file, projectId, documentType, generateTestCases);
        if (res.error) {
          setResult({ success: false, error: res.error });
        } else {
          setResult({ success: true, ...res });
        }
      } catch (e2) {
        setResult({ success: false, error: e2.message });
      }
    }
    setUploading(false);
  };

  const clearUploadState = () => {
    setUploading(false);
    setProgress([]);
    setResult(null);
  }

  const value = {
    uploading,
    progress,
    result,
    documentType,
    setDocumentType,
    generateTestCases,
    setGenerateTestCases,
    startUpload,
    clearUploadState,
  };

  return (
    <UploadContext.Provider value={value}>
      {children}
    </UploadContext.Provider>
  );
};
