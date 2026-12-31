package com.taimoor.chat.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taimoor.chat.config.WebSocketAuthInterceptor;
import com.taimoor.chat.dto.RoomRequest;
import com.taimoor.chat.dto.UserRequest;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import com.taimoor.chat.repository.ChatUserRepository;
import com.taimoor.chat.service.ChatException;
import com.taimoor.chat.service.PresenceService;
import com.taimoor.chat.service.RoomService;
import com.taimoor.chat.service.UserService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.transaction.annotation.Transactional;

/** STOMP auth interceptor: CONNECT, SUBSCRIBE and DISCONNECT handling. */
@SpringBootTest
@Transactional
class WebSocketAuthInterceptorTest {

    @Autowired
    private WebSocketAuthInterceptor interceptor;
    @Autowired
    private UserService users;
    @Autowired
    private RoomService rooms;
    @Autowired
    private PresenceService presence;
    @Autowired
    private ChatUserRepository userRepository;

    private static String uniqueName(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private Message<byte[]> message(StompCommand command, Map<String, String> nativeHeaders,
                                    Map<String, Object> sessionAttributes) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        nativeHeaders.forEach(accessor::setNativeHeader);
        if (sessionAttributes != null) {
            accessor.setSessionAttributes(new HashMap<>(sessionAttributes));
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Map<String, String> connectHeaders(String username) {
        return Map.of("apiKey", "chat-local-2026", "username", username);
    }

    @Test
    void validConnectStoresUsernameAndAutoCreatesUser() {
        String username = uniqueName("ws");
        Map<String, Object> session = new HashMap<>();
        Message<byte[]> msg = message(StompCommand.CONNECT, connectHeaders(username), session);
        interceptor.preSend(msg, (MessageChannel) null);
        // preSend writes into the same session-attributes map instance.
        StompHeaderAccessor after = StompHeaderAccessor.wrap(msg);
        assertEquals(username, after.getSessionAttributes().get("username"));
        assertTrue(userRepository.existsByUsername(username));
    }

    @Test
    void connectWithWrongApiKeyIsRejected() {
        String username = uniqueName("ws");
        Message<byte[]> msg = message(StompCommand.CONNECT,
                Map.of("apiKey", "wrong-key", "username", username), new HashMap<>());
        assertThrows(IllegalArgumentException.class,
                () -> interceptor.preSend(msg, (MessageChannel) null));
    }

    @Test
    void connectWithoutUsernameIsRejected() {
        Message<byte[]> msg = message(StompCommand.CONNECT,
                Map.of("apiKey", "chat-local-2026"), new HashMap<>());
        assertThrows(IllegalArgumentException.class,
                () -> interceptor.preSend(msg, (MessageChannel) null));
    }

    @Test
    void connectWithInvalidUsernameIsRejected() {
        Message<byte[]> msg = message(StompCommand.CONNECT,
                Map.of("apiKey", "chat-local-2026", "username", "bad name!"), new HashMap<>());
        assertThrows(IllegalArgumentException.class,
                () -> interceptor.preSend(msg, (MessageChannel) null));
    }

    @Test
    void subscribeToPublicRoomIsAllowed() {
        String creator = users.createUser(new UserRequest(uniqueName("u"), null, null)).getUsername();
        Room room = rooms.createRoom(new RoomRequest("Pub " + UUID.randomUUID().toString().substring(0, 6),
                null, RoomType.PUBLIC, creator));
        Message<byte[]> msg = message(StompCommand.SUBSCRIBE, Map.of(),
                Map.of("username", creator));
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(msg);
        accessor.setDestination("/topic/rooms/" + room.getId());
        Message<byte[]> withDestination = MessageBuilder.createMessage(
                new byte[0], accessor.getMessageHeaders());
        interceptor.preSend(withDestination, (MessageChannel) null);
    }

    @Test
    void subscribeToPrivateRoomAsOutsiderIsForbidden() {
        String creator = users.createUser(new UserRequest(uniqueName("u"), null, null)).getUsername();
        String outsider = users.createUser(new UserRequest(uniqueName("u"), null, null)).getUsername();
        Room room = rooms.createRoom(new RoomRequest("Priv " + UUID.randomUUID().toString().substring(0, 6),
                null, RoomType.PRIVATE, creator));
        Message<byte[]> msg = message(StompCommand.SUBSCRIBE, Map.of(),
                Map.of("username", outsider));
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(msg);
        accessor.setDestination("/topic/rooms/" + room.getId());
        Message<byte[]> withDestination = MessageBuilder.createMessage(
                new byte[0], accessor.getMessageHeaders());
        ChatException ex = assertThrows(ChatException.class,
                () -> interceptor.preSend(withDestination, (MessageChannel) null));
        assertEquals(403, ex.getStatus());
    }

    @Test
    void disconnectRemovesPresence() {
        String username = uniqueName("ws");
        users.ensureUser(username);
        UUID roomId = UUID.randomUUID();
        presence.heartbeat(roomId, username);
        assertTrue(presence.isOnline(roomId, username));
        Message<byte[]> msg = message(StompCommand.DISCONNECT, Map.of(),
                Map.of("username", username));
        interceptor.preSend(msg, (MessageChannel) null);
        assertFalse(presence.isOnline(roomId, username));
    }
}
