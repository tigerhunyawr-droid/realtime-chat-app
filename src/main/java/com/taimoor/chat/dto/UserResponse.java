package com.taimoor.chat.dto;

import com.taimoor.chat.model.ChatUser;
import java.time.Instant;
import java.util.UUID;

public record UserResponse(UUID id, String username, String displayName,
                           String colour, Instant createdAt) {
    public static UserResponse from(ChatUser user) {
        return new UserResponse(user.getId(), user.getUsername(),
                user.getDisplayName(), user.getColour(), user.getCreatedAt());
    }
}
