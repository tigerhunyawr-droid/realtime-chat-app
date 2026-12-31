// API base + key are configurable so the same build can point at a deployed
// backend: set VITE_API_URL (e.g. https://realtime-chat-api.onrender.com)
// and VITE_API_KEY in the hosting dashboard. Local dev keeps the Vite
// proxy defaults (empty base, demo key). The key is a public demo key, not
// a secret — real deployments should use per-user auth instead.
const API_BASE = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '');
const API_KEY = import.meta.env.VITE_API_KEY || 'chat-local-2026';

async function request(path, options = {}) {
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      'X-API-Key': API_KEY,
      ...(options.headers || {})
    }
  });
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    throw new Error(body.detail || `Request failed: ${response.status}`);
  }
  if (response.status === 204) return null;
  return response.json();
}

export const api = {
  listRooms: (page = 0) => request(`/api/v1/rooms?page=${page}&size=50`),
  createRoom: (name, type, createdBy) =>
    request('/api/v1/rooms', {
      method: 'POST',
      body: JSON.stringify({ name, type, createdBy })
    }),
  joinRoom: (roomId, username) =>
    request(`/api/v1/rooms/${roomId}/join`, {
      method: 'POST',
      body: JSON.stringify({ username })
    }),
  listMembers: (roomId) => request(`/api/v1/rooms/${roomId}/members`),
  history: (roomId, page = 0) =>
    request(`/api/v1/rooms/${roomId}/messages?page=${page}&size=50`),
  sendMessage: (roomId, senderUsername, content) =>
    request(`/api/v1/rooms/${roomId}/messages`, {
      method: 'POST',
      body: JSON.stringify({ senderUsername, content })
    }),
  editMessage: (messageId, username, content) =>
    request(`/api/v1/messages/${messageId}`, {
      method: 'PATCH',
      body: JSON.stringify({ username, content })
    }),
  deleteMessage: (messageId, username) =>
    request(`/api/v1/messages/${messageId}?username=${encodeURIComponent(username)}`, {
      method: 'DELETE'
    }),
  addReaction: (messageId, username, emoji) =>
    request(`/api/v1/messages/${messageId}/reactions`, {
      method: 'POST',
      body: JSON.stringify({ username, emoji })
    }),
  search: (q) => request(`/api/v1/search?q=${encodeURIComponent(q)}&size=20`),
  createUser: (username) =>
    request('/api/v1/users', { method: 'POST', body: JSON.stringify({ username }) }),
  unread: (roomId, username) =>
    request(`/api/v1/rooms/${roomId}/unread?username=${encodeURIComponent(username)}`),
  markRead: (roomId, username) =>
    request(`/api/v1/rooms/${roomId}/read`, {
      method: 'POST',
      body: JSON.stringify({ username })
    }),
  presence: (roomId) => request(`/api/v1/rooms/${roomId}/presence`),
  adminStats: () => request('/api/v1/admin/stats')
};

export { API_KEY, API_BASE };
