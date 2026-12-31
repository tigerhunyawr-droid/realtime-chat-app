import { useEffect, useState } from 'react';
import { api } from '../api/client';

/** Admin panel: totals, today's activity, online users, top rooms. */
export default function AdminPanel() {
  const [stats, setStats] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.adminStats()
      .then(setStats)
      .catch((e) => setError(e.message));
  }, []);

  if (error) return <p className="error">{error}</p>;
  if (!stats) return <p className="muted">Loading stats…</p>;

  return (
    <section className="admin">
      <h2>Admin stats</h2>
      <div className="stat-grid">
        <div className="stat"><strong>{stats.totalUsers}</strong><span>Users</span></div>
        <div className="stat"><strong>{stats.totalRooms}</strong><span>Rooms</span></div>
        <div className="stat"><strong>{stats.totalMessages}</strong><span>Messages</span></div>
        <div className="stat"><strong>{stats.messagesToday}</strong><span>Messages today</span></div>
        <div className="stat"><strong>{stats.onlineUsersNow}</strong><span>Online now</span></div>
      </div>
      <h3>Top rooms by messages</h3>
      {stats.topRooms.length === 0 ? (
        <p className="muted">No messages yet.</p>
      ) : (
        <ol>
          {stats.topRooms.map((room) => (
            <li key={room.roomId}>
              {room.roomName} — {room.messageCount} messages
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
