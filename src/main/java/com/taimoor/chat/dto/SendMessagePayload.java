package com.taimoor.chat.dto;

import jakarta.validation.constraints.NotBlank;

/** Payload a STOMP client sends to /app/rooms/{roomId}/send. */
public record SendMessagePayload(
        @NotBlank(message = "content is required")
        String content
) {
}
