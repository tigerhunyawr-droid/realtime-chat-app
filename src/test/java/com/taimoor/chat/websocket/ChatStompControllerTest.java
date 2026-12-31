package com.taimoor.chat.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.taimoor.chat.dto.MessageResponse;
import com.taimoor.chat.dto.SendMessagePayload;
import com.taimoor.chat.dto.TypingMessage;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import com.taimoor.chat.repository.MessageRepository;
import com.taimoor.chat.service.PresenceService;
import com.taimoor.chat.service.RoomService;
import com.taimoor.chat.service.UserService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * STOMP controller logic without real sockets: the handler methods are
 * called directly with a session carrying the authenticated username, the
 * same way the interceptor sets it up after a CONNECT.
 */
@SpringBootTest
@Transactional
class ChatStompControllerTest {

    @Autowired
    private ChatStompController controller;
    @Autowired
    private UserService users;
    @Autowired
    private RoomService rooms;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private PresenceService presence;

    @MockBean
    private SimpMessagingTemplate broker;

    private static String uniqueName(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private SimpMessageHeaderAccessor accessorFor(String username) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create();
        accessor.setSessionAttributes(new HashMap<>(Map.of("username", username)));
        return accessor;
    }

    private Room createRoom(String creator) {
        return rooms.createRoom(new com.taimoor.chat.dto.RoomRequest(
                "Room " + UUID.randomUUID().toString().substring(0, 6),
                null, RoomType.PUBLIC, creator));
    }

    @Test
    void sendMessageSavesAndBroadcastsToRoomTopic() {
        String sender = users.createUser(
                new com.taimoor.chat.dto.UserRequest(uniqueName("u"), null, null)).getUsername();
        Room room = createRoom(sender);
        controller.sendMessage(room.getId(), new SendMessagePayload("hello stomp"),
                accessorFor(sender));

        assertEquals(1, messages.countByRoom(room));
        ArgumentCaptor<MessageResponse> payload = ArgumentCaptor.forClass(MessageResponse.class);
        verify(broker).convertAndSend(eq("/topic/rooms/" + room.getId()), payload.capture());
        assertEquals("hello stomp", payload.getValue().content());
        assertEquals(sender, payload.getValue().senderUsername());
        assertNotNull(payload.getValue().id());
    }

    @Test
    void typingBroadcastGoesToTypingTopic() {
        String sender = users.createUser(
                new com.taimoor.chat.dto.UserRequest(uniqueName("u"), null, null)).getUsername();
        Room room = createRoom(sender);
        controller.typing(room.getId(), new TypingMessage(sender, true), accessorFor(sender));

        ArgumentCaptor<TypingMessage> payload = ArgumentCaptor.forClass(TypingMessage.class);
        verify(broker).convertAndSend(eq("/topic/rooms/" + room.getId() + "/typing"),
                payload.capture());
        assertEquals(sender, payload.getValue().username());
        assertTrue(payload.getValue().typing());
    }

    @Test
    void heartbeatBroadcastsPresenceList() {
        String sender = users.createUser(
                new com.taimoor.chat.dto.UserRequest(uniqueName("u"), null, null)).getUsername();
        Room room = createRoom(sender);
        controller.heartbeat(room.getId(), accessorFor(sender));

        assertTrue(presence.isOnline(room.getId(), sender));
        verify(broker).convertAndSend(eq("/topic/rooms/" + room.getId() + "/presence"),
                org.mockito.ArgumentMatchers.any(com.taimoor.chat.dto.PresenceMessage.class));
    }

    @Test
    void stompErrorHandlerReturnsErrorMap() {
        Map<String, String> error = controller.handleStompError(
                new IllegalArgumentException("Room not found: x"));
        assertEquals("Room not found: x", error.get("error"));
    }
}
