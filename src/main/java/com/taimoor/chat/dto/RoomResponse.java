package com.taimoor.chat.dto;

import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import java.time.Instant;
import java.util.UUID;

public record RoomResponse(UUID id, String name, String description, RoomType type,
                           String createdBy, Instant createdAt,
                           long memberCount, long messageCount) {
    public static RoomResponse from(Room room, long memberCount, long messageCount) {
        return new RoomResponse(room.getId(), room.getName(), room.getDescription(),
                room.getType(), room.getCreatedBy(), room.getCreatedAt(),
                memberCount, messageCount);
    }
}
