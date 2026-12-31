import { useEffect, useState } from 'react';
import { api } from './api/client';
import ChatRoom from './components/ChatRoom.jsx';
import AdminPanel from './components/AdminPanel.jsx';

export default function App() {
  const [username, setUsername] = useState('');
  const [joined, setJoined] = useState(false);
  const [rooms, setRooms] = useState([]);
  const [activeRoom, setActiveRoom] = useState(null);
  const [showAdmin, setShowAdmin] = useState(false);
  const [newRoomName, setNewRoomName] = useState('');
  const [newRoomType, setNewRoomType] = useState('PUBLIC');
  const [error, setError] = useState('');
  const [unread, setUnread] = useState({});

  async function loadRooms() {
    try {
      const page = await api.listRooms();
      setRooms(page.content);
    } catch (e) {
      setError(e.message);
    }
  }

  useEffect(() => {
    if (joined) loadRooms();
  }, [joined]);

  async function join(event) {
    event.preventDefault();
    const name = username.trim();
    if (!name) return;
    try {
      // Create the profile if it does not exist yet (409 means it does).
      await api.createUser(name).catch((e) => {
        if (!e.message.includes('already taken')) throw e;
      });
      setUsername(name);
      setJoined(true);
    } catch (e) {
      setError(e.message);
    }
  }

  async function createRoom(event) {
    event.preventDefault();
    if (!newRoomName.trim()) return;
    try {
      const room = await api.createRoom(newRoomName.trim(), newRoomType, username);
      setNewRoomName('');
      setRooms((prev) => [room, ...prev]);
      setActiveRoom(room);
    } catch (e) {
      setError(e.message);
    }
  }

  async function openRoom(room) {
    try {
      // Join public rooms automatically; private rooms need an admin add.
      await api.joinRoom(room.id, username).catch((e) => {
        if (!e.message.includes('already a member')) throw e;
      });
      const unreadCount = await api.unread(room.id, username).catch(() => ({ unreadCount: 0 }));
      setUnread((prev) => ({ ...prev, [room.id]: unreadCount.unreadCount }));
      setActiveRoom(room);
      setShowAdmin(false);
    } catch (e) {
      setError(e.message);
    }
  }

  if (!joined) {
    return (
      <main className="login">
        <h1>Real-Time Chat</h1>
        <p className="muted">
          Rooms, live messages, typing indicators and presence — powered by
          Spring Boot + STOMP WebSocket.
        </p>
        <form onSubmit={join}>
          <label>
            Pick a username
            <input
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="e.g. taimoor"
              maxLength={30}
            />
          </label>
          <button type="submit">Join the chat</button>
        </form>
        {error && <p className="error">{error}</p>}
        <p className="muted small">
          Usernames are 3–30 characters: letters, digits, underscore, dot and hyphen.
        </p>
      </main>
    );
  }

  return (
    <main className="layout">
      <aside className="sidebar">
        <h1>Real-Time Chat</h1>
        <p className="muted">Signed in as <strong>@{username}</strong></p>
        <button className="ghost" onClick={() => setShowAdmin((v) => !v)}>
          {showAdmin ? 'Hide admin stats' : 'Show admin stats'}
        </button>

        <h2>Rooms</h2>
        {error && <p className="error">{error}</p>}
        <ul className="room-list">
          {rooms.map((room) => (
            <li key={room.id}>
              <button
                className={activeRoom?.id === room.id ? 'active' : ''}
                onClick={() => openRoom(room)}
              >
                {room.type === 'PRIVATE' ? '🔒 ' : '# '}{room.name}
                {unread[room.id] > 0 && (
                  <span className="badge">{unread[room.id]}</span>
                )}
              </button>
            </li>
          ))}
        </ul>
        {rooms.length === 0 && <p className="muted">No rooms yet — create one below.</p>}

        <form className="new-room" onSubmit={createRoom}>
          <input
            value={newRoomName}
            onChange={(e) => setNewRoomName(e.target.value)}
            placeholder="New room name"
            maxLength={80}
          />
          <select value={newRoomType} onChange={(e) => setNewRoomType(e.target.value)}>
            <option value="PUBLIC">Public</option>
            <option value="PRIVATE">Private</option>
          </select>
          <button type="submit">Create room</button>
        </form>
      </aside>

      <div className="content">
        {showAdmin ? (
          <AdminPanel />
        ) : activeRoom ? (
          <ChatRoom
            room={activeRoom}
            username={username}
            onLeave={() => { setActiveRoom(null); loadRooms(); }}
          />
        ) : (
          <div className="empty">
            <h2>Pick a room to start chatting</h2>
            <p className="muted">
              Messages arrive live over WebSocket. Try the search box inside a
              room, react with an emoji, or watch the typing indicator.
            </p>
          </div>
        )}
      </div>
    </main>
  );
}
