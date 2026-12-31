package com.taimoor.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Payload a STOMP client sends to /app/rooms/{roomId}/send. */
public record SendMessagePayload(
        @NotBlank(message = "content is required")
        @Size(max = 2000, message = "content must be at most 2000 characters")
        String content
) {
}
