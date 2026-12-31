# Real-Time Chat App

A production-ready real-time chat application: public and private chat rooms,
live messaging over WebSocket (STOMP), online presence, typing indicators,
emoji reactions, message search, unread counts, and a React frontend.

Built with **Spring Boot 3.3.5 + Java 17** on the backend and **React 18 + Vite**
on the frontend. Part of a 30-day portfolio challenge (Day 11).

## Features

- **Chat rooms** — create public or private rooms; the creator becomes the
  first admin. Public rooms accept anyone; private rooms only accept members
  added by an admin.
- **Live messaging** — messages sent over STOMP WebSocket arrive instantly
  for every subscriber of the room topic. REST sending works too, for bots
  and integrations.
- **Message history** — paged REST history, newest first.
- **Edit & soft delete** — only the sender can edit or delete their own
  message; deletes keep a `[deleted]` placeholder so history stays readable.
- **Reactions** — emoji reactions per message, grouped with counts and
  usernames (idempotent per user + emoji).
- **Presence** — heartbeat-based online lists per room and globally;
  a user counts as online for 30 seconds after their last heartbeat.
- **Typing indicators** — "X is typing…" broadcast to the room, with a
  5-second expiry.
- **Search** — full-text search across messages, filterable by room and sender.
- **Unread counts** — per-member read watermark; mark a room read to clear it.
- **Admin stats** — totals, messages today, users online now, top rooms.
- **API-key auth** — `X-API-Key` header (REST) and `apiKey` STOMP header;
  public reads are open, writes and admin endpoints need the key.
- **Rate limiting** — token bucket, 30 REST sends per user per room per minute
  (429 + `Retry-After` when exceeded).
- **Observability** — RFC 7807 ProblemDetail errors, `X-Request-Id` tracing,
  Swagger UI, Actuator health.

## Architecture

```
React frontend (Vite)
  │  REST /api/v1/*  +  STOMP over SockJS at /ws
  ▼
Spring Boot API
  ├─ Controllers (REST): users, rooms, messages, search, admin, presence
  ├─ ChatStompController: /app/rooms/{id}/send|typing|presence
  ├─ WebSocketAuthInterceptor: apiKey + username on CONNECT, private-room
  │  check on SUBSCRIBE, presence cleanup on DISCONNECT
  ├─ Services: User, Room, Message, Admin, Presence, Typing, RateLimiter
  ├─ Filters: ApiKeyFilter (constant-time compare), RequestIdFilter
  └─ Simple in-memory STOMP broker (/topic/…)
        │
        ▼
  JPA (H2 in dev, PostgreSQL in prod)
  users · rooms · room_members · messages · message_reactions
```

Presence and typing state live in memory (per-instance). For a multi-instance
deployment they would move to Redis; the service interfaces are deliberately
small so that swap is a one-class change.

## How to run

### Backend (Java 17 + Maven)

```bash
mvn spring-boot:run
# API: http://localhost:8080
# Swagger UI: http://localhost:8080/swagger-ui.html
# H2 console: http://localhost:8080/h2-console (JDBC URL jdbc:h2:mem:chat, user sa, no password)
```

### Frontend (Node 20+)

```bash
cd frontend
npm install
npm run dev     # http://localhost:5173 (proxies /api and /ws to :8080)
npm run build   # production build into frontend/dist
```

### Docker (app + PostgreSQL)

```bash
docker compose up --build
```

The compose file runs the `prod` profile against PostgreSQL. Set
`APP_API_KEY` and `DB_PASSWORD` in the environment (or a `.env` file) to
override the development defaults. The same variables work for a plain jar:

```bash
java -jar target/realtime-chat-app-1.0.0.jar --spring.profiles.active=prod
# Requires: APP_API_KEY, DB_URL, DB_USER, DB_PASSWORD
```

## Deploy for free (Vercel frontend + Render backend)

Vercel only hosts the static frontend; the Spring Boot backend needs its
own host. Both steps below are free-tier.

**1. Backend on Render (do this first — the frontend needs its URL).**
Render dashboard → New → Blueprint → connect this repo. `render.yaml`
creates the web service (`realtime-chat-api`, Docker, free plan) and a
free Postgres database, and wires `APP_API_KEY` (auto-generated),
`CHAT_ALLOWED_ORIGINS` (the Vercel URL), and the database credentials.
Note the service URL, e.g. `https://realtime-chat-api.onrender.com`.
Free-tier note: the service sleeps after inactivity, so the first request
after a while can take ~30–60 seconds to wake it up.

**2. Frontend on Vercel.** Import the repo, set **Root Directory** to
`frontend` (the `vercel.json` there already sets the Vite build command,
output directory, and security headers). Then add two environment
variables:
- `VITE_API_URL` = the Render service URL from step 1
- `VITE_API_KEY` = the same value as Render's `APP_API_KEY`
(If `VITE_API_URL` is empty the app falls back to same-origin `/api`,
which is what local `npm run dev` uses through the Vite proxy.)
The app will be live at e.g. `https://realtime-chat-app.vercel.app`.

**Security notes.** The shipped key (`chat-local-2026`) is a public demo
key — the frontend bundle is readable by anyone, so never treat it as a
secret; real deployments should use per-user auth. The backend enforces
the 2000-character message limit on both REST and STOMP, rate-limits
writes (30/min), sends `X-Content-Type-Options`, `X-Frame-Options` and
`Referrer-Policy` headers on every response (plus a strict CSP on
`/api/*`), and only allows WebSocket handshakes from origins listed in
`CHAT_ALLOWED_ORIGINS`. The Vercel CSP keeps `'unsafe-inline'` in
`style-src` because message avatars use dynamic inline background
colours; scripts stay `'self'` only.

## WebSocket protocol

Connect to `ws://localhost:8080/ws` (SockJS endpoint; native WebSocket
clients use `ws://localhost:8080/ws/websocket`). Send these headers on
CONNECT:

| Header | Value |
| --- | --- |
| `apiKey` | The shared API key (`chat-local-2026` in dev) |
| `username` | Your username (3–30 chars; profile auto-created on first connect) |

### Destinations

| Direction | Destination | Payload |
| --- | --- | --- |
| Send | `/app/rooms/{roomId}/send` | `{"content": "hello"}` |
| Receive | `/topic/rooms/{roomId}` | `MessageResponse` (see below) |
| Send | `/app/rooms/{roomId}/typing` | `{"username": "taimoor", "typing": true}` |
| Receive | `/topic/rooms/{roomId}/typing` | `{"username": "taimoor", "typing": true}` |
| Send | `/app/rooms/{roomId}/presence` | (empty — heartbeat) |
| Receive | `/topic/rooms/{roomId}/presence` | `{"roomId": "…", "onlineUsernames": ["taimoor"]}` |
| Errors | `/user/queue/errors` | `{"error": "…"}` |

### MessageResponse shape

```json
{
  "id": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
  "roomId": "1c2d3e4f-5a6b-7c8d-9e0f-1a2b3c4d5e6f",
  "senderUsername": "taimoor",
  "senderDisplayName": "Taimoor",
  "senderColour": "#4F46E5",
  "content": "hello",
  "deleted": false,
  "createdAt": "2026-12-31T14:00:00Z",
  "editedAt": null,
  "reactions": [{ "emoji": "👍", "count": 2, "usernames": ["taimoor", "anas"] }]
}
```

### Minimal JavaScript client (SockJS + STOMP)

```js
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

const client = new Client({
  webSocketFactory: () => new SockJS('http://localhost:8080/ws'),
  connectHeaders: { apiKey: 'chat-local-2026', username: 'taimoor' },
  onConnect: () => {
    client.subscribe('/topic/rooms/' + roomId, (frame) => {
      console.log('new message:', JSON.parse(frame.body));
    });
    client.publish({
      destination: '/app/rooms/' + roomId + '/send',
      body: JSON.stringify({ content: 'hello' })
    });
  }
});
client.activate();
```

## REST API

Base URL: `http://localhost:8080/api/v1`. All writes and admin endpoints need
the `X-API-Key` header; reads listed as public do not.

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| POST | `/users` | Key | Create a user profile |
| GET | `/users` | Public | List users (paged) |
| GET | `/users/{username}` | Public | Get one profile |
| PATCH | `/users/{username}` | Key | Update display name / colour |
| POST | `/rooms` | Key | Create a room (creator becomes admin) |
| GET | `/rooms` | Public | List rooms (`?type=PUBLIC&q=name`) |
| GET | `/rooms/{roomId}` | Public | Get one room |
| DELETE | `/rooms/{roomId}?requestedBy={username}` | Key | Delete a room (admin only) |
| GET | `/rooms/{roomId}/members` | Public | List members |
| POST | `/rooms/{roomId}/members` | Key | Add a member (`{"username", "role"}`) |
| POST | `/rooms/{roomId}/join` | Key | Join a public room |
| DELETE | `/rooms/{roomId}/members/{username}?requestedBy={username}` | Key | Remove a member |
| POST | `/rooms/{roomId}/read` | Key | Mark room read (`{"username"}`) |
| GET | `/rooms/{roomId}/unread?username={username}` | Public | Unread count |
| GET | `/rooms/{roomId}/messages` | Public | History, newest first (paged) |
| POST | `/rooms/{roomId}/messages` | Key | Send a message (rate limited) |
| PATCH | `/messages/{messageId}` | Key | Edit own message |
| DELETE | `/messages/{messageId}?username={username}` | Key | Soft-delete own message |
| POST | `/messages/{messageId}/reactions` | Key | Add a reaction (`{"username", "emoji"}`) |
| DELETE | `/messages/{messageId}/reactions?username=&emoji=` | Key | Remove a reaction |
| GET | `/search?q=&roomId=&sender=` | Public | Search messages |
| POST | `/presence/heartbeat` | Key | Heartbeat (`{"username", "roomId"}`) |
| GET | `/rooms/{roomId}/presence` | Public | Who is online in a room |
| GET | `/presence/online` | Public | Everyone online anywhere |
| GET | `/admin/stats` | Key | Totals, today, top rooms |

Errors use RFC 7807 ProblemDetail (`type`, `title`, `status`, `detail`,
`instance`). Rate limiting returns `429` with a `Retry-After` header.

## Try it with curl

```bash
KEY="chat-local-2026"
BASE="http://localhost:8080/api/v1"

# Create a user
curl -s -X POST "$BASE/users" -H "X-API-Key: $KEY" \
  -H "Content-Type: application/json" \
  -d '{"username": "taimoor"}'

# Create a public room
curl -s -X POST "$BASE/rooms" -H "X-API-Key: $KEY" \
  -H "Content-Type: application/json" \
  -d '{"name": "General", "type": "PUBLIC", "createdBy": "taimoor"}'

# Send a message (replace ROOM_ID with the id from the previous call)
curl -s -X POST "$BASE/rooms/ROOM_ID/messages" -H "X-API-Key: $KEY" \
  -H "Content-Type: application/json" \
  -d '{"senderUsername": "taimoor", "content": "Hello, everyone!"}'

# Read the history (no key needed — it is a public read)
curl -s "$BASE/rooms/ROOM_ID/messages"

# Search for a word
curl -s "$BASE/search?q=Hello"

# React to a message (replace MESSAGE_ID)
curl -s -X POST "$BASE/messages/MESSAGE_ID/reactions" -H "X-API-Key: $KEY" \
  -H "Content-Type: application/json" \
  -d '{"username": "taimoor", "emoji": "👍"}'

# Admin stats
curl -s "$BASE/admin/stats" -H "X-API-Key: $KEY"
```

## Screenshots

<!-- Add screenshots of the rooms sidebar, live chat view and admin panel here. -->

## Tech stack

- **Backend:** Java 17, Spring Boot 3.3.5, Spring WebSocket (STOMP) + SockJS,
  Spring Data JPA, Hibernate, Bean Validation, springdoc-openapi, Actuator
- **Database:** H2 (dev), PostgreSQL 16 (prod)
- **Frontend:** React 18, Vite 5, @stomp/stompjs, sockjs-client
- **Tests:** JUnit 5, Spring Boot Test, MockMvc, Mockito — 114 tests
- **CI:** GitHub Actions (backend `mvn test` + frontend `npm run build`)

## Configuration

| Property | Default | Description |
| --- | --- | --- |
| `chat.api-key` (`APP_API_KEY`) | `chat-local-2026` | Shared API key |
| `chat.allowed-origins` (`CHAT_ALLOWED_ORIGINS`) | `http://localhost:5173,http://localhost:3000,http://localhost:8080` | Origins allowed to open the `/ws` handshake |
| `chat.presence-timeout-seconds` | `30` | Heartbeat age before offline |
| `chat.typing-timeout-seconds` | `5` | Typing indicator lifetime |
| `chat.rate-limit-per-minute` | `30` | REST sends per user per room |

## License

MIT — see [LICENSE](LICENSE).
