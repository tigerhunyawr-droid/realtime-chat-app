package com.taimoor.chat.dto;

import com.taimoor.chat.model.Message;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One message as the API and the WebSocket broadcast return it. */
public record MessageResponse(UUID id, UUID roomId, String senderUsername,
                              String senderDisplayName, String senderColour,
                              String content, boolean deleted,
                              Instant createdAt, Instant editedAt,
                              List<ReactionResponse> reactions) {
    public static MessageResponse from(Message message, List<ReactionResponse> reactions) {
        return new MessageResponse(
                message.getId(),
                message.getRoom().getId(),
                message.getSender().getUsername(),
                message.getSender().getDisplayName(),
                message.getSender().getColour(),
                message.getContent(),
                message.isDeleted(),
                message.getCreatedAt(),
                message.getEditedAt(),
                reactions);
    }
}
