package com.taimoor.chat.service;

import com.taimoor.chat.dto.AdminStatsResponse;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.repository.ChatUserRepository;
import com.taimoor.chat.repository.MessageRepository;
import com.taimoor.chat.repository.RoomRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Numbers for the admin panel: totals, today's activity, top rooms. */
@Service
@Transactional(readOnly = true)
public class AdminService {

    private final ChatUserRepository users;
    private final RoomRepository rooms;
    private final MessageRepository messages;
    private final PresenceService presence;

    public AdminService(ChatUserRepository users, RoomRepository rooms,
                        MessageRepository messages, PresenceService presence) {
        this.users = users;
        this.rooms = rooms;
        this.messages = messages;
        this.presence = presence;
    }

    public AdminStatsResponse stats() {
        Instant startOfToday = Instant.now().truncatedTo(ChronoUnit.DAYS);
        List<AdminStatsResponse.TopRoom> topRooms = new ArrayList<>();
        for (Object[] row : messages.topRoomIds(PageRequest.of(0, 5))) {
            UUID roomId = (UUID) row[0];
            long count = ((Number) row[1]).longValue();
            String name = rooms.findById(roomId).map(Room::getName).orElse("(deleted)");
            topRooms.add(new AdminStatsResponse.TopRoom(roomId, name, count));
        }
        return new AdminStatsResponse(
                users.count(),
                rooms.count(),
                messages.count(),
                messages.countByCreatedAtAfter(startOfToday),
                presence.onlineUsersGlobal().size(),
                topRooms);
    }
}
