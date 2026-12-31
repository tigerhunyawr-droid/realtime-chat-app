package com.taimoor.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReactionRequest(
        @NotBlank(message = "username is required")
        String username,
        @NotBlank(message = "emoji is required")
        @Size(max = 10, message = "emoji must be at most 10 characters")
        String emoji
) {
}
