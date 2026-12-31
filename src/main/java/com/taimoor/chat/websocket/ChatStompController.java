package com.taimoor.chat.websocket;

import com.taimoor.chat.config.WebSocketAuthInterceptor;
import com.taimoor.chat.dto.MessageResponse;
import com.taimoor.chat.dto.PresenceMessage;
import com.taimoor.chat.dto.SendMessagePayload;
import com.taimoor.chat.dto.TypingMessage;
import com.taimoor.chat.model.Message;
import com.taimoor.chat.service.MessageService;
import com.taimoor.chat.service.PresenceService;
import com.taimoor.chat.service.TypingService;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

/**
 * Live chat over STOMP. Every handler trusts the username stored in the
 * session by {@link WebSocketAuthInterceptor} — clients never supply the
 * sender name themselves.
 */
@Controller
public class ChatStompController {

    private final MessageService messages;
    private final PresenceService presence;
    private final TypingService typing;
    private final SimpMessagingTemplate broker;

    public ChatStompController(MessageService messages, PresenceService presence,
                               TypingService typing, SimpMessagingTemplate broker) {
        this.messages = messages;
        this.presence = presence;
        this.typing = typing;
        this.broker = broker;
    }

    /** Save the message, then broadcast it to everyone in the room. */
    @MessageMapping("/rooms/{roomId}/send")
    public void sendMessage(@DestinationVariable UUID roomId,
                            @Valid @Payload SendMessagePayload payload,
                            SimpMessageHeaderAccessor accessor) {
        String username = WebSocketAuthInterceptor.usernameOf(accessor);
        Message saved = messages.sendMessage(roomId, username, payload.content());
        broker.convertAndSend("/topic/rooms/" + roomId, messages.toResponse(saved.getId()));
    }

    /** Typing indicator: rebroadcast to everyone else in the room. */
    @MessageMapping("/rooms/{roomId}/typing")
    public void typing(@DestinationVariable UUID roomId,
                       @Payload TypingMessage typingMessage,
                       SimpMessageHeaderAccessor accessor) {
        String username = WebSocketAuthInterceptor.usernameOf(accessor);
        typing.setTyping(roomId, username, typingMessage.typing());
        broker.convertAndSend("/topic/rooms/" + roomId + "/typing",
                new TypingMessage(username, typingMessage.typing()));
    }

    /** Heartbeat: refresh presence and broadcast the online list. */
    @MessageMapping("/rooms/{roomId}/presence")
    public void heartbeat(@DestinationVariable UUID roomId,
                          SimpMessageHeaderAccessor accessor) {
        String username = WebSocketAuthInterceptor.usernameOf(accessor);
        presence.heartbeat(roomId, username);
        broker.convertAndSend("/topic/rooms/" + roomId + "/presence",
                new PresenceMessage(roomId, presence.onlineUsers(roomId)));
    }

    /** STOMP errors (bad room, bad input, ...) go to the sender only. */
    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public Map<String, String> handleStompError(Exception ex) {
        return Map.of("error", ex.getMessage() == null ? "Invalid message." : ex.getMessage());
    }
}
