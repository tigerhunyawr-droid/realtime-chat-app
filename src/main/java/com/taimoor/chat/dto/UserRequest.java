package com.taimoor.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Create or update a user profile. */
public record UserRequest(
        @NotBlank(message = "username is required")
        @Size(min = 3, max = 30, message = "username must be 3-30 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_.-]+$",
                message = "username may only contain letters, digits, underscore, dot and hyphen")
        String username,
        @Size(max = 60, message = "displayName must be at most 60 characters")
        String displayName,
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$",
                message = "colour must be a hex colour like #4F46E5")
        String colour
) {
}
