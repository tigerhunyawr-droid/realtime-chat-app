package com.taimoor.chat.service;

import com.taimoor.chat.config.ChatProperties;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * In-memory typing indicators. A "typing" event stays visible for
 * {@code chat.typing-timeout-seconds} (default 5 s); the frontend re-sends
 * while the user keeps typing and sends {@code typing=false} on send/blur.
 */
@Service
public class TypingService {

    private final ChatProperties properties;
    /** roomId -> (username -> last typing event) */
    private final Map<UUID, Map<String, Instant>> typing = new ConcurrentHashMap<>();

    public TypingService(ChatProperties properties) {
        this.properties = properties;
    }

    public void setTyping(UUID roomId, String username, boolean isTyping) {
        if (isTyping) {
            typing.computeIfAbsent(roomId, id -> new ConcurrentHashMap<>())
                    .put(username, Instant.now());
        } else {
            Map<String, Instant> room = typing.get(roomId);
            if (room != null) {
                room.remove(username);
            }
        }
    }

    /** Usernames currently typing in a room, excluding {@code except}. */
    public List<String> typingUsers(UUID roomId, String except) {
        Map<String, Instant> room = typing.get(roomId);
        if (room == null) {
            return List.of();
        }
        Instant cutoff = Instant.now().minusSeconds(properties.getTypingTimeoutSeconds());
        return room.entrySet().stream()
                .filter(entry -> entry.getValue().isAfter(cutoff))
                .map(Map.Entry::getKey)
                .filter(name -> !name.equals(except))
                .sorted()
                .toList();
    }
}
