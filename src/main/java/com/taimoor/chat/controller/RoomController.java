package com.taimoor.chat.controller;

import com.taimoor.chat.dto.MemberResponse;
import com.taimoor.chat.dto.PageResponse;
import com.taimoor.chat.dto.RoomRequest;
import com.taimoor.chat.dto.RoomResponse;
import com.taimoor.chat.model.MemberRole;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import com.taimoor.chat.service.RoomService;
import com.taimoor.chat.service.ValidationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rooms")
@Tag(name = "Rooms", description = "Chat rooms and their members.")
public class RoomController {

    private final RoomService rooms;

    public RoomController(RoomService rooms) {
        this.rooms = rooms;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a room. The creator becomes its first admin.")
    public RoomResponse createRoom(@Valid @RequestBody RoomRequest request) {
        Room room = rooms.createRoom(request);
        return RoomResponse.from(room, 1, 0);
    }

    @GetMapping
    @Operation(summary = "List rooms (public), optionally filtered by type or name search.")
    public PageResponse<RoomResponse> listRooms(
            @RequestParam(name = "type", required = false) RoomType type,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return PageResponse.from(rooms.listRooms(type, query,
                        PageRequest.of(page, size, Sort.by("name")))
                .map(room -> RoomResponse.from(room,
                        rooms.memberCount(room.getId()), rooms.messageCount(room.getId()))));
    }

    @GetMapping("/{roomId}")
    @Operation(summary = "Get one room (public).")
    public RoomResponse getRoom(@PathVariable("roomId") UUID roomId) {
        Room room = rooms.getRoom(roomId);
        return RoomResponse.from(room, rooms.memberCount(roomId), rooms.messageCount(roomId));
    }

    @DeleteMapping("/{roomId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a room. Only a room admin (or its creator) can do this.")
    public void deleteRoom(@PathVariable("roomId") UUID roomId,
                           @RequestParam(name = "requestedBy") String requestedBy) {
        rooms.deleteRoom(roomId, requestedBy);
    }

    @GetMapping("/{roomId}/members")
    @Operation(summary = "List the members of a room (public).")
    public List<MemberResponse> listMembers(@PathVariable("roomId") UUID roomId) {
        return rooms.listMembers(roomId);
    }

    @PostMapping("/{roomId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a member. Public rooms: anyone can join; private rooms: an admin adds members.")
    public MemberResponse addMember(@PathVariable("roomId") UUID roomId,
                                    @RequestBody Map<String, String> body) {
        String username = body.get("username");
        if (username == null || username.isBlank()) {
            throw new ValidationException("username is required");
        }
        String role = body.get("role");
        MemberRole memberRole = role == null ? null : MemberRole.valueOf(role.toUpperCase());
        return MemberResponse.from(rooms.addMember(roomId, username, memberRole));
    }

    @PostMapping("/{roomId}/join")
    @Operation(summary = "Join a public room (fails with 403 for private rooms).")
    public MemberResponse joinRoom(@PathVariable("roomId") UUID roomId,
                                   @RequestBody Map<String, String> body) {
        String username = body.get("username");
        if (username == null || username.isBlank()) {
            throw new ValidationException("username is required");
        }
        return MemberResponse.from(rooms.joinRoom(roomId, username));
    }

    @DeleteMapping("/{roomId}/members/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a member (self-removal, or an admin removing someone else).")
    public void removeMember(@PathVariable("roomId") UUID roomId,
                             @PathVariable("username") String username,
                             @RequestParam(name = "requestedBy") String requestedBy) {
        rooms.removeMember(roomId, username, requestedBy);
    }

    @PostMapping("/{roomId}/read")
    @Operation(summary = "Mark a room read up to now (clears the unread count).")
    public Map<String, Object> markRead(@PathVariable("roomId") UUID roomId,
                                        @RequestBody Map<String, String> body) {
        String username = body.get("username");
        if (username == null || username.isBlank()) {
            throw new ValidationException("username is required");
        }
        rooms.markRead(roomId, username);
        return Map.of("roomId", roomId, "unreadCount", 0);
    }

    @GetMapping("/{roomId}/unread")
    @Operation(summary = "Unread message count for a member (public).")
    public Map<String, Object> unreadCount(@PathVariable("roomId") UUID roomId,
                                           @RequestParam(name = "username") String username) {
        return Map.of("roomId", roomId, "username", username,
                "unreadCount", rooms.unreadCount(roomId, username));
    }
}
