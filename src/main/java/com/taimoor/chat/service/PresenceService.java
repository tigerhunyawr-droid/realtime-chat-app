package com.taimoor.chat.service;

import com.taimoor.chat.config.ChatProperties;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * In-memory online presence. A user is online in a room while their last
 * heartbeat is younger than {@code chat.presence-timeout-seconds}
 * (default 30 s); the frontend heartbeats every 10 s. Stale entries are
 * dropped lazily on read, so no background thread is needed.
 */
@Service
public class PresenceService {

    private final ChatProperties properties;
    /** roomId -> (username -> last heartbeat) */
    private final Map<UUID, Map<String, Instant>> heartbeats = new ConcurrentHashMap<>();
    /** username -> last heartbeat anywhere (global online set) */
    private final Map<String, Instant> globalHeartbeats = new ConcurrentHashMap<>();

    public PresenceService(ChatProperties properties) {
        this.properties = properties;
    }

    public void heartbeat(UUID roomId, String username) {
        Instant now = Instant.now();
        heartbeats.computeIfAbsent(roomId, id -> new ConcurrentHashMap<>()).put(username, now);
        globalHeartbeats.put(username, now);
    }

    /** Usernames currently online in a room, sorted alphabetically. */
    public List<String> onlineUsers(UUID roomId) {
        Map<String, Instant> room = heartbeats.get(roomId);
        if (room == null) {
            return List.of();
        }
        Instant cutoff = Instant.now().minusSeconds(properties.getPresenceTimeoutSeconds());
        return room.entrySet().stream()
                .filter(entry -> entry.getValue().isAfter(cutoff))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
    }

    /** All usernames with a recent heartbeat in any room. */
    public List<String> onlineUsersGlobal() {
        Instant cutoff = Instant.now().minusSeconds(properties.getPresenceTimeoutSeconds());
        return globalHeartbeats.entrySet().stream()
                .filter(entry -> entry.getValue().isAfter(cutoff))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
    }

    public boolean isOnline(UUID roomId, String username) {
        return onlineUsers(roomId).contains(username);
    }

    /** Remove a user from every presence map (on WebSocket disconnect). */
    public void removeUser(String username) {
        heartbeats.values().forEach(room -> room.remove(username));
        globalHeartbeats.remove(username);
    }
}
