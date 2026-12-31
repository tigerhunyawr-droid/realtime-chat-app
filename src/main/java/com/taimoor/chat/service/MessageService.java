package com.taimoor.chat.service;

import com.taimoor.chat.dto.MessageResponse;
import com.taimoor.chat.dto.ReactionResponse;
import com.taimoor.chat.model.ChatUser;
import com.taimoor.chat.model.Message;
import com.taimoor.chat.model.MessageReaction;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.repository.ChatUserRepository;
import com.taimoor.chat.repository.MessageReactionRepository;
import com.taimoor.chat.repository.MessageRepository;
import com.taimoor.chat.repository.RoomRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Messages: send (REST and WebSocket share this), history, search, edit,
 * soft delete, and emoji reactions.
 */
@Service
@Transactional
public class MessageService {

    private final MessageRepository messages;
    private final MessageReactionRepository reactions;
    private final RoomRepository rooms;
    private final ChatUserRepository users;

    public MessageService(MessageRepository messages, MessageReactionRepository reactions,
                          RoomRepository rooms, ChatUserRepository users) {
        this.messages = messages;
        this.reactions = reactions;
        this.rooms = rooms;
        this.users = users;
    }

    public Message sendMessage(UUID roomId, String senderUsername, String content) {
        Room room = rooms.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
        ChatUser sender = users.findByUsername(senderUsername)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + senderUsername + "' not found."));
        if (content == null || content.isBlank()) {
            throw new ValidationException("content is required");
        }
        if (content.length() > 2000) {
            throw new ValidationException("content must be at most 2000 characters");
        }
        return messages.save(new Message(room, sender, content.strip()));
    }

    /** History mapped inside the transaction: MessageResponse reads the
     * lazy sender association, which would fail outside the session. */
    @Transactional(readOnly = true)
    public Page<MessageResponse> history(UUID roomId, Pageable pageable) {
        Room room = rooms.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
        return messages.findByRoomOrderByCreatedAtDesc(room, pageable)
                .map(this::toResponse);
    }

    /** Search mapped inside the transaction, for the same reason. */
    @Transactional(readOnly = true)
    public Page<MessageResponse> search(String query, UUID roomId, String sender, Pageable pageable) {
        if (query == null || query.isBlank()) {
            throw new ValidationException("Search query 'q' is required.");
        }
        Room room = null;
        if (roomId != null) {
            room = rooms.findById(roomId)
                    .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
        }
        return messages.search(query.strip(), room, sender, pageable)
                .map(this::toResponse);
    }

    public Message editMessage(UUID messageId, String username, String newContent) {
        Message message = getMessage(messageId);
        if (!message.getSender().getUsername().equals(username)) {
            throw new ChatException(403, "Only the sender can edit this message.");
        }
        if (message.isDeleted()) {
            throw new ChatException(409, "A deleted message cannot be edited.");
        }
        if (newContent == null || newContent.isBlank()) {
            throw new ValidationException("content is required");
        }
        if (newContent.length() > 2000) {
            throw new ValidationException("content must be at most 2000 characters");
        }
        message.markEdited(newContent.strip());
        return messages.save(message);
    }

    public Message deleteMessage(UUID messageId, String username) {
        Message message = getMessage(messageId);
        if (!message.getSender().getUsername().equals(username)) {
            throw new ChatException(403, "Only the sender can delete this message.");
        }
        if (message.isDeleted()) {
            throw new ChatException(409, "Message is already deleted.");
        }
        message.markDeleted();
        return messages.save(message);
    }

    public MessageReaction addReaction(UUID messageId, String username, String emoji) {
        Message message = getMessage(messageId);
        ChatUser user = users.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' not found."));
        if (message.isDeleted()) {
            throw new ChatException(409, "Cannot react to a deleted message.");
        }
        return reactions.findByMessageAndUserAndEmoji(message, user, emoji)
                .orElseGet(() -> reactions.save(new MessageReaction(message, user, emoji)));
    }

    public void removeReaction(UUID messageId, String username, String emoji) {
        Message message = getMessage(messageId);
        ChatUser user = users.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' not found."));
        reactions.findByMessageAndUserAndEmoji(message, user, emoji)
                .ifPresent(reactions::delete);
    }

    @Transactional(readOnly = true)
    public List<ReactionResponse> reactionsFor(Message message) {
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (MessageReaction reaction : reactions.findByMessage(message)) {
            grouped.computeIfAbsent(reaction.getEmoji(), e -> new java.util.ArrayList<>())
                    .add(reaction.getUser().getUsername());
        }
        return grouped.entrySet().stream()
                .map(entry -> new ReactionResponse(entry.getKey(),
                        entry.getValue().size(), entry.getValue()))
                .toList();
    }

    /**
     * Map a message to its response. The message is re-fetched inside this
     * transaction so its lazy sender association loads; mapping a detached
     * entity outside a session throws LazyInitializationException.
     */
    @Transactional(readOnly = true)
    public MessageResponse toResponse(UUID messageId) {
        return toResponse(getMessage(messageId));
    }

    @Transactional(readOnly = true)
    public MessageResponse toResponse(Message message) {
        return MessageResponse.from(message, reactionsFor(message));
    }

    @Transactional(readOnly = true)
    public Message getMessage(UUID messageId) {
        return messages.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found: " + messageId));
    }
}
