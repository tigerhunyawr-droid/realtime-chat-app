package com.taimoor.chat.controller;

import com.taimoor.chat.dto.PresenceMessage;
import com.taimoor.chat.service.PresenceService;
import com.taimoor.chat.service.ValidationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Presence", description = "Online presence (heartbeat + who is online).")
public class PresenceController {

    private final PresenceService presence;

    public PresenceController(PresenceService presence) {
        this.presence = presence;
    }

    @PostMapping("/presence/heartbeat")
    @Operation(summary = "Send a heartbeat (REST fallback for clients not on the socket).")
    public PresenceMessage heartbeat(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String roomId = body.get("roomId");
        if (username == null || username.isBlank()) {
            throw new ValidationException("username is required");
        }
        if (roomId == null || roomId.isBlank()) {
            throw new ValidationException("roomId is required");
        }
        UUID id;
        try {
            id = UUID.fromString(roomId);
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("roomId must be a valid UUID");
        }
        presence.heartbeat(id, username);
        return new PresenceMessage(id, presence.onlineUsers(id));
    }

    @GetMapping("/rooms/{roomId}/presence")
    @Operation(summary = "Usernames currently online in a room (public).")
    public PresenceMessage onlineInRoom(@PathVariable("roomId") UUID roomId) {
        return new PresenceMessage(roomId, presence.onlineUsers(roomId));
    }

    @GetMapping("/presence/online")
    @Operation(summary = "All usernames currently online anywhere (public).")
    public List<String> onlineGlobal() {
        return presence.onlineUsersGlobal();
    }
}
