import { useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { api, API_KEY, API_BASE } from '../api/client';

const REACTIONS = ['👍', '❤️', '😂', '🎉', '🔥'];

/** One room's live view: messages, typing, presence, composer, reactions. */
export default function ChatRoom({ room, username, onLeave }) {
  const [messages, setMessages] = useState([]);
  const [members, setMembers] = useState([]);
  const [online, setOnline] = useState([]);
  const [typing, setTyping] = useState([]);
  const [draft, setDraft] = useState('');
  const [search, setSearch] = useState('');
  const [searchResults, setSearchResults] = useState(null);
  const [error, setError] = useState('');
  const [connected, setConnected] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [editingText, setEditingText] = useState('');
  const clientRef = useRef(null);
  const typingTimeoutRef = useRef(null);
  const bottomRef = useRef(null);

  // Load history + members, then open the STOMP connection.
  useEffect(() => {
    let cancelled = false;
    api.history(room.id)
      .then((page) => !cancelled && setMessages([...page.content].reverse()))
      .catch((e) => !cancelled && setError(e.message));
    api.listMembers(room.id)
      .then((list) => !cancelled && setMembers(list))
      .catch(() => {});
    api.presence(room.id)
      .then((p) => !cancelled && setOnline(p.onlineUsernames))
      .catch(() => {});

    const client = new Client({
      webSocketFactory: () => new SockJS(`${API_BASE}/ws`),
      connectHeaders: { apiKey: API_KEY, username },
      reconnectDelay: 5000,
      onConnect: () => {
        setConnected(true);
        client.subscribe(`/topic/rooms/${room.id}`, (frame) => {
          const incoming = JSON.parse(frame.body);
          setMessages((prev) => {
            if (prev.some((m) => m.id === incoming.id)) return prev;
            return [...prev, incoming];
          });
        });
        client.subscribe(`/topic/rooms/${room.id}/typing`, (frame) => {
          const event = JSON.parse(frame.body);
          setTyping((prev) => {
            const others = prev.filter((name) => name !== event.username);
            return event.typing ? [...others, event.username] : others;
          });
        });
        client.subscribe(`/topic/rooms/${room.id}/presence`, (frame) => {
          setOnline(JSON.parse(frame.body).onlineUsernames);
        });
        // First heartbeat so everyone sees us as online.
        client.publish({ destination: `/app/rooms/${room.id}/presence` });
        api.markRead(room.id, username).catch(() => {});
      },
      onStompError: () => setError('WebSocket error: check the API key and username.'),
      onDisconnect: () => setConnected(false)
    });
    client.activate();
    clientRef.current = client;

    // Heartbeat every 10 s so presence stays fresh (30 s timeout).
    const heartbeat = setInterval(() => {
      if (client.active) {
        client.publish({ destination: `/app/rooms/${room.id}/presence` });
      }
    }, 10000);

    return () => {
      cancelled = true;
      clearInterval(heartbeat);
      client.deactivate();
    };
  }, [room.id, username]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  function sendTyping(isTyping) {
    clientRef.current?.publish({
      destination: `/app/rooms/${room.id}/typing`,
      body: JSON.stringify({ username, typing: isTyping })
    });
  }

  function handleDraftChange(value) {
    setDraft(value);
    sendTyping(true);
    clearTimeout(typingTimeoutRef.current);
    typingTimeoutRef.current = setTimeout(() => sendTyping(false), 2000);
  }

  function sendMessage(event) {
    event.preventDefault();
    const content = draft.trim();
    if (!content || !connected) return;
    clientRef.current.publish({
      destination: `/app/rooms/${room.id}/send`,
      body: JSON.stringify({ content })
    });
    setDraft('');
    sendTyping(false);
  }

  async function runSearch(event) {
    event.preventDefault();
    if (!search.trim()) return setSearchResults(null);
    try {
      const page = await api.search(search.trim());
      setSearchResults(page.content.filter((m) => m.roomId === room.id));
    } catch (e) {
      setError(e.message);
    }
  }

  async function react(messageId, emoji) {
    try {
      const reactions = await api.addReaction(messageId, username, emoji);
      setMessages((prev) =>
        prev.map((m) => (m.id === messageId ? { ...m, reactions } : m)));
    } catch (e) {
      setError(e.message);
    }
  }

  async function saveEdit(messageId) {
    try {
      const updated = await api.editMessage(messageId, username, editingText);
      setMessages((prev) => prev.map((m) => (m.id === messageId ? updated : m)));
      setEditingId(null);
    } catch (e) {
      setError(e.message);
    }
  }

  async function removeMessage(messageId) {
    try {
      const updated = await api.deleteMessage(messageId, username);
      setMessages((prev) => prev.map((m) => (m.id === messageId ? updated : m)));
    } catch (e) {
      setError(e.message);
    }
  }

  const shown = searchResults ?? messages;

  return (
    <section className="chat">
      <header className="chat-header">
        <div>
          <h2>{room.name}</h2>
          <p className="muted">
            {room.type === 'PRIVATE' ? 'Private room' : 'Public room'}
            {' · '}{members.length} member{members.length === 1 ? '' : 's'}
            {' · '}{online.length} online
            {' · '}<span className={connected ? 'online-dot' : 'offline-dot'}>
              {connected ? 'Live' : 'Connecting…'}
            </span>
          </p>
        </div>
        <button className="ghost" onClick={onLeave}>← All rooms</button>
      </header>

      {error && <p className="error">{error}</p>}

      <form className="search-bar" onSubmit={runSearch}>
        <input
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search messages in this room…"
        />
        <button type="submit">Search</button>
        {searchResults && (
          <button type="button" className="ghost" onClick={() => { setSearchResults(null); setSearch(''); }}>
            Clear
          </button>
        )}
      </form>

      <div className="online-list">
        <strong>Online:</strong>{' '}
        {online.length ? online.join(', ') : 'nobody yet — say hello!'}
      </div>

      <div className="messages">
        {shown.length === 0 && <p className="muted">No messages yet. Be the first!</p>}
        {shown.map((message) => (
          <article
            key={message.id}
            className={
              message.deleted
                ? 'message deleted'
                : message.senderUsername === username
                  ? 'message own'
                  : 'message'
            }
          >
            <span className="avatar" style={{ background: message.senderColour }}>
              {message.senderDisplayName?.[0]?.toUpperCase()}
            </span>
            <div className="message-body">
              <div className="message-meta">
                <strong>{message.senderDisplayName}</strong>
                <span className="muted">@{message.senderUsername}</span>
                <span className="muted">
                  {new Date(message.createdAt).toLocaleTimeString()}
                  {message.editedAt ? ' · edited' : ''}
                </span>
              </div>
              {editingId === message.id ? (
                <div className="edit-box">
                  <input
                    value={editingText}
                    onChange={(e) => setEditingText(e.target.value)}
                  />
                  <button onClick={() => saveEdit(message.id)}>Save</button>
                  <button className="ghost" onClick={() => setEditingId(null)}>Cancel</button>
                </div>
              ) : (
                <p>{message.content}</p>
              )}
              {!message.deleted && (
                <div className="message-actions">
                  {REACTIONS.map((emoji) => (
                    <button key={emoji} onClick={() => react(message.id, emoji)} title="React">
                      {emoji}
                    </button>
                  ))}
                  {message.reactions?.map((r) => (
                    <span key={r.emoji} className="reaction">
                      {r.emoji} {r.count}
                    </span>
                  ))}
                  {message.senderUsername === username && (
                    <>
                      <button onClick={() => { setEditingId(message.id); setEditingText(message.content); }}>
                        Edit
                      </button>
                      <button onClick={() => removeMessage(message.id)}>Delete</button>
                    </>
                  )}
                </div>
              )}
            </div>
          </article>
        ))}
        <div ref={bottomRef} />
      </div>

      {typing.length > 0 && (
        <p className="typing">
          {typing.join(', ')} {typing.length === 1 ? 'is' : 'are'} typing
          <span className="typing-dots" aria-hidden="true"><i /><i /><i /></span>
        </p>
      )}

      <form className="composer" onSubmit={sendMessage}>
        <input
          value={draft}
          onChange={(e) => handleDraftChange(e.target.value)}
          placeholder={connected ? 'Type a message…' : 'Connecting…'}
          disabled={!connected}
          maxLength={2000}
        />
        <button type="submit" disabled={!connected || !draft.trim()}>Send</button>
      </form>
    </section>
  );
}
