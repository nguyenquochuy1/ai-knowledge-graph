import { useRef, useEffect } from 'react';
import { useTasks } from '../TasksContext';

export default function ChatPage({ project }) {
  const { 
    chatMessages: messages, 
    chatInput: input, 
    setChatInput: setInput, 
    isChatLoading: loading, 
    sendChatMessage 
  } = useTasks();

  const messagesEndRef = useRef(null);

  const scrollToBottom = () => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  };

  useEffect(scrollToBottom, [messages]);

  const handleSend = () => {
    sendChatMessage(project, scrollToBottom);
  };

  const suggestedQuestions = [
    'Which Jira tickets implement SCR-004?',
    'Which requirements are not covered by Jira?',
    'What will be affected if REQ-023 changes?',
    'Show me the payment flow.',
    'Where is SCR-004 implemented?',
    'List all screens and their requirements.',
    'What APIs does the Product Detail screen call?',
  ];

  if (!project) {
    return (
      <>
        <div className="page-header"><h1 className="page-title">AI Chat</h1></div>
        <div className="page-body">
          <div className="empty-state">
            <div className="empty-state-icon">💬</div>
            <div className="empty-state-title">No project selected</div>
            <div className="empty-state-text">Create or select a project to chat with AI about your project knowledge.</div>
          </div>
        </div>
      </>
    );
  }

  return (
    <>
      <div className="page-header">
        <h1 className="page-title">💬 AI Chat</h1>
        <span className="badge badge-blue">{project.name}</span>
      </div>
      <div className="page-body" style={{ display: 'flex', flexDirection: 'column', height: 'calc(100vh - 84px)', padding: '0 32px' }}>
        <div className="chat-container">
          {/* Messages */}
          <div className="chat-messages">
            {messages.length === 0 && (
              <div style={{ textAlign: 'center', padding: '40px 0' }}>
                <div style={{ fontSize: 48, marginBottom: 16 }}>🧠</div>
                <div style={{ fontSize: 18, fontWeight: 600, marginBottom: 8 }}>
                  Ask me anything about your project
                </div>
                <div style={{ color: 'var(--text-muted)', fontSize: 14, marginBottom: 24 }}>
                  I can answer questions based on your Knowledge Graph, documents, and Jira data.
                </div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, justifyContent: 'center' }}>
                  {suggestedQuestions.map((q, i) => (
                    <button
                      key={i}
                      className="btn btn-secondary btn-sm"
                      onClick={() => { setInput(q); }}
                      style={{ fontSize: 12 }}
                    >
                      {q}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {messages.map((msg, i) => (
              <div key={i} className={`chat-bubble ${msg.role}`}>
                <div style={{ whiteSpace: 'pre-wrap' }}>{msg.content}</div>
                {msg.referencedNodes?.length > 0 && (
                  <div style={{ marginTop: 8, display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                    {msg.referencedNodes.map((ref, j) => (
                      <span key={j} className="badge badge-blue" style={{ fontSize: 10 }}>
                        {ref}
                      </span>
                    ))}
                  </div>
                )}
              </div>
            ))}

            {loading && (
              <div className="chat-bubble ai" style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <div className="loading-spinner" style={{ width: 16, height: 16 }} />
                <span style={{ color: 'var(--text-muted)' }}>Thinking...</span>
              </div>
            )}

            <div ref={messagesEndRef} />
          </div>

          {/* Input */}
          <div className="chat-input-area">
            <input
              className="chat-input"
              placeholder="Ask a question about your project..."
              value={input}
              onChange={e => setInput(e.target.value)}
              onKeyDown={e => e.key === 'Enter' && !e.shiftKey && handleSend()}
              disabled={loading}
            />
            <button
              className="btn btn-primary"
              onClick={handleSend}
              disabled={loading || !input.trim()}
            >
              {loading ? '⏳' : '➤'} Send
            </button>
          </div>
        </div>
      </div>
    </>
  );
}
