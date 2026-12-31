package com.taimoor.chat.dto;

import java.util.List;
import java.util.UUID;

/** Admin dashboard numbers. */
public record AdminStatsResponse(long totalUsers, long totalRooms, long totalMessages,
                                 long messagesToday, long onlineUsersNow,
                                 List<TopRoom> topRooms) {
    public record TopRoom(UUID roomId, String roomName, long messageCount) {
    }
}
