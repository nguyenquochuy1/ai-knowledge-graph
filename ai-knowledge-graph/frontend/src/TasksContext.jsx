import React, { createContext, useContext, useState, useRef } from 'react';
import api from './services/api';

const TasksContext = createContext(null);

export const useTasks = () => {
  return useContext(TasksContext);
};

export const TasksProvider = ({ children }) => {
  // Jira Tasks
  const [isSyncingJira, setIsSyncingJira] = useState(false);
  
  // Source Code Tasks
  const [isScanningCommits, setIsScanningCommits] = useState(false);
  const [isScanningCode, setIsScanningCode] = useState(false);
  const [sourceMessage, setSourceMessage] = useState("");

  const triggerJiraSync = async (project, onSuccess) => {
    if (!project) return;
    if (!project.jiraHost || !project.jiraToken) {
      alert("Please configure Jira Host URL and Jira Personal Access Token in the Dashboard settings first.");
      return;
    }
    
    setIsSyncingJira(true);
    try {
      await api.syncJira(project.id || project.businessId || project.projectId);
      if (onSuccess) await onSuccess();
    } catch (e) {
      console.error("Sync failed", e);
    } finally {
      setIsSyncingJira(false);
    }
  };

  const triggerScanCommits = async (project) => {
    if (!project) return;
    if (!project.gitRepoUrl) {
      alert("Please configure Git Repository URL in the Dashboard settings first.");
      return;
    }
    
    setIsScanningCommits(true);
    setSourceMessage("");
    try {
      await api.scanCommits(project.id || project.businessId || project.projectId);
      setSourceMessage("Git commits scanned successfully.");
    } catch (e) {
      setSourceMessage("Failed to scan commits.");
    } finally {
      setIsScanningCommits(false);
    }
  };

  const triggerScanCode = async (project) => {
    if (!project) return;
    if (!project.gitRepoUrl) {
      alert("Please configure Git Repository URL in the Dashboard settings first.");
      return;
    }
    
    setIsScanningCode(true);
    setSourceMessage("");
    try {
      await api.scanCode(project.id || project.businessId || project.projectId);
      setSourceMessage("Source code parsed successfully.");
    } catch (e) {
      setSourceMessage("Failed to parse source code.");
    } finally {
      setIsScanningCode(false);
    }
  };

  // Chat Tasks
  const [chatMessages, setChatMessages] = useState([]);
  const [chatInput, setChatInput] = useState('');
  const [isChatLoading, setIsChatLoading] = useState(false);
  const chatLoadingRef = useRef(false);

  // Analysis Tasks
  const [coverage, setCoverage] = useState(null);
  const [conflicts, setConflicts] = useState([]);
  const [impactNodeId, setImpactNodeId] = useState("");
  const [impactedNodes, setImpactedNodes] = useState([]);
  const [isAnalyzing, setIsAnalyzing] = useState(false);

  const sendChatMessage = async (project, onSuccess) => {
    if (!chatInput.trim() || !project || chatLoadingRef.current) return;
    const question = chatInput.trim();
    setChatInput('');
    setChatMessages(prev => [...prev, { role: 'user', content: question }]);
    chatLoadingRef.current = true;
    setIsChatLoading(true);

    try {
      const response = await api.chat(question, project.id || project.businessId || project.projectId);
      setChatMessages(prev => [...prev, {
        role: 'ai',
        content: response.answer,
        referencedNodes: response.referencedNodes,
      }]);
    } catch (e) {
      setChatMessages(prev => [...prev, {
        role: 'ai',
        content: `⚠️ Error: ${e.message}. Make sure the backend server and Ollama are running.`,
      }]);
    }
    chatLoadingRef.current = false;
    setIsChatLoading(false);
    if (onSuccess) onSuccess();
  };

  const loadAnalysis = async (project) => {
    if (!project) return;
    const projectId = project.id || project.businessId || project.projectId;
    try {
      const covRes = await fetch(`/api/analysis/coverage?projectId=${projectId}`);
      if (covRes.ok) setCoverage(await covRes.json());
      const confRes = await fetch(`/api/analysis/conflicts?projectId=${projectId}`);
      if (confRes.ok) setConflicts(await confRes.json());
    } catch (e) {
      console.error(e);
    }
  };

  const runImpactAnalysis = async () => {
    if (!impactNodeId) return;
    setIsAnalyzing(true);
    try {
      const res = await fetch(`/api/analysis/impact/${impactNodeId}`);
      if (res.ok) setImpactedNodes(await res.json());
    } catch (e) {
      console.error(e);
    } finally {
      setIsAnalyzing(false);
    }
  };

  const value = {
    isSyncingJira,
    triggerJiraSync,
    
    isScanningCommits,
    isScanningCode,
    sourceMessage,
    triggerScanCommits,
    triggerScanCode,

    chatMessages,
    setChatMessages,
    chatInput,
    setChatInput,
    isChatLoading,
    sendChatMessage,

    coverage,
    conflicts,
    impactNodeId,
    setImpactNodeId,
    impactedNodes,
    isAnalyzing,
    loadAnalysis,
    runImpactAnalysis
  };

  return (
    <TasksContext.Provider value={value}>
      {children}
    </TasksContext.Provider>
  );
};
