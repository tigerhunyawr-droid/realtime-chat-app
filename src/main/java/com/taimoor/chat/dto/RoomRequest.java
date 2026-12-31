package com.taimoor.chat.dto;

import com.taimoor.chat.model.RoomType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RoomRequest(
        @NotBlank(message = "name is required")
        @Size(max = 80, message = "name must be at most 80 characters")
        String name,
        @Size(max = 500, message = "description must be at most 500 characters")
        String description,
        RoomType type,
        @NotBlank(message = "createdBy is required")
        String createdBy
) {
}
