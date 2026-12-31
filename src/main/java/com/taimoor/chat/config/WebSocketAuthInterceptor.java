package com.taimoor.chat.config;

import com.taimoor.chat.service.PresenceService;
import com.taimoor.chat.service.RoomService;
import com.taimoor.chat.service.UserService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * Authenticates STOMP sessions. On CONNECT the client must send
 * {@code apiKey} and {@code username} headers; the key is compared in
 * constant time and the username must be a valid profile name (auto-created
 * on first connect). The username is stored in the session attributes so
 * message handlers can trust it. On SUBSCRIBE to a private room topic the
 * user must be a member. On DISCONNECT the user is removed from presence.
 */
@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    static final String SESSION_USERNAME = "username";

    private final ChatProperties properties;
    private final UserService users;
    private final RoomService rooms;
    private final PresenceService presence;

    public WebSocketAuthInterceptor(ChatProperties properties, UserService users,
                                    RoomService rooms, PresenceService presence) {
        this.properties = properties;
        this.users = users;
        this.rooms = rooms;
        this.presence = presence;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            String apiKey = accessor.getFirstNativeHeader("apiKey");
            if (apiKey == null || !constantTimeEquals(apiKey, properties.getApiKey())) {
                throw new IllegalArgumentException("Invalid or missing apiKey header.");
            }
            String username = accessor.getFirstNativeHeader("username");
            if (username == null || !username.matches("^[a-zA-Z0-9_.-]{3,30}$")) {
                throw new IllegalArgumentException(
                        "A valid username header (3-30 chars, letters/digits/._-) is required.");
            }
            users.ensureUser(username);
            Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
            if (sessionAttributes == null) {
                sessionAttributes = new java.util.HashMap<>();
                accessor.setSessionAttributes(sessionAttributes);
            }
            sessionAttributes.put(SESSION_USERNAME, username);
        } else if (command == StompCommand.SUBSCRIBE) {
            String destination = accessor.getDestination();
            if (destination != null && destination.startsWith("/topic/rooms/")) {
                String[] parts = destination.split("/");
                // /topic/rooms/{roomId} or /topic/rooms/{roomId}/typing|presence
                if (parts.length >= 4) {
                    try {
                        UUID roomId = UUID.fromString(parts[3]);
                        String username = usernameOf(accessor);
                        rooms.requireReadable(roomId, username);
                    } catch (IllegalArgumentException ex) {
                        throw new IllegalArgumentException("Invalid room id in subscription.");
                    }
                }
            }
        } else if (command == StompCommand.DISCONNECT) {
            String username = usernameOf(accessor);
            if (username != null) {
                presence.removeUser(username);
            }
        }
        return message;
    }

    public static String usernameOf(org.springframework.messaging.simp.SimpMessageHeaderAccessor accessor) {
        Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
        if (sessionAttributes == null) {
            return null;
        }
        Object username = sessionAttributes.get(SESSION_USERNAME);
        return username == null ? null : username.toString();
    }

    private static boolean constantTimeEquals(String a, String b) {
        byte[] x = a.getBytes(StandardCharsets.UTF_8);
        byte[] y = b.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(x, y);
    }
}
