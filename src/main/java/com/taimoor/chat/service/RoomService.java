package com.taimoor.chat.service;

import com.taimoor.chat.dto.RoomRequest;
import com.taimoor.chat.model.ChatUser;
import com.taimoor.chat.model.MemberRole;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomMember;
import com.taimoor.chat.model.RoomType;
import com.taimoor.chat.repository.ChatUserRepository;
import com.taimoor.chat.repository.MessageRepository;
import com.taimoor.chat.repository.RoomMemberRepository;
import com.taimoor.chat.repository.RoomRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rooms and membership. The creator becomes the room's first ADMIN member.
 * Public rooms accept any user as a member; private rooms only accept users
 * added by an admin. Reading a private room requires membership.
 */
@Service
@Transactional
public class RoomService {

    private final RoomRepository rooms;
    private final RoomMemberRepository members;
    private final ChatUserRepository users;
    private final MessageRepository messages;

    public RoomService(RoomRepository rooms, RoomMemberRepository members,
                       ChatUserRepository users, MessageRepository messages) {
        this.rooms = rooms;
        this.members = members;
        this.users = users;
        this.messages = messages;
    }

    public Room createRoom(RoomRequest request) {
        ChatUser creator = users.findByUsername(request.createdBy())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + request.createdBy() + "' not found."));
        RoomType type = request.type() == null ? RoomType.PUBLIC : request.type();
        Room room = rooms.save(new Room(request.name().strip(),
                request.description() == null ? null : request.description().strip(),
                type, creator.getUsername()));
        members.save(new RoomMember(room, creator, MemberRole.ADMIN));
        return room;
    }

    @Transactional(readOnly = true)
    public Room getRoom(UUID roomId) {
        return rooms.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
    }

    @Transactional(readOnly = true)
    public Page<Room> listRooms(RoomType type, String query, Pageable pageable) {
        if (query != null && !query.isBlank()) {
            return rooms.searchByName(query.strip(), pageable);
        }
        if (type != null) {
            return rooms.findByType(type, pageable);
        }
        return rooms.findAll(pageable);
    }

    /** A user may read a public room, or a private room they belong to. */
    @Transactional(readOnly = true)
    public void requireReadable(UUID roomId, String username) {
        Room room = getRoom(roomId);
        if (room.getType() == RoomType.PUBLIC) {
            return;
        }
        if (username == null || !isMember(roomId, username)) {
            throw new ChatException(403, "Private room: only members can read it.");
        }
    }

    @Transactional(readOnly = true)
    public boolean isMember(UUID roomId, String username) {
        Room room = getRoom(roomId);
        return users.findByUsername(username)
                .map(user -> members.existsByRoomAndUser(room, user))
                .orElse(false);
    }

    public RoomMember addMember(UUID roomId, String username, MemberRole role) {
        Room room = getRoom(roomId);
        ChatUser user = users.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' not found."));
        if (members.existsByRoomAndUser(room, user)) {
            throw new ChatException(409, "User '" + username + "' is already a member.");
        }
        return members.save(new RoomMember(room, user,
                role == null ? MemberRole.MEMBER : role));
    }

    /** Any user can join a public room; private rooms need an admin add. */
    public RoomMember joinRoom(UUID roomId, String username) {
        Room room = getRoom(roomId);
        if (room.getType() == RoomType.PRIVATE) {
            throw new ChatException(403, "Private room: ask an admin to add you.");
        }
        return addMember(roomId, username, MemberRole.MEMBER);
    }

    public void removeMember(UUID roomId, String username, String requestedBy) {
        Room room = getRoom(roomId);
        ChatUser target = users.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' not found."));
        RoomMember membership = members.findByRoomAndUser(room, target)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' is not a member of this room."));
        boolean selfRemoval = requestedBy != null && requestedBy.equals(username);
        boolean requesterIsAdmin = requestedBy != null && isAdmin(roomId, requestedBy);
        if (!selfRemoval && !requesterIsAdmin) {
            throw new ChatException(403, "Only an admin can remove other members.");
        }
        if (membership.getRole() == MemberRole.ADMIN && !selfRemoval) {
            long admins = members.findByRoom(room).stream()
                    .filter(m -> m.getRole() == MemberRole.ADMIN).count();
            if (admins <= 1) {
                throw new ChatException(409, "Cannot remove the last admin of a room.");
            }
        }
        members.delete(membership);
    }

    @Transactional(readOnly = true)
    public boolean isAdmin(UUID roomId, String username) {
        Room room = getRoom(roomId);
        return users.findByUsername(username)
                .flatMap(user -> members.findByRoomAndUser(room, user))
                .map(member -> member.getRole() == MemberRole.ADMIN)
                .orElse(false);
    }

    /** Members mapped inside the transaction: MemberResponse reads the
     * lazy user association, which would fail outside the session. */
    @Transactional(readOnly = true)
    public List<com.taimoor.chat.dto.MemberResponse> listMembers(UUID roomId) {
        return members.findByRoom(getRoom(roomId)).stream()
                .map(com.taimoor.chat.dto.MemberResponse::from)
                .toList();
    }

    public void markRead(UUID roomId, String username) {
        Room room = getRoom(roomId);
        ChatUser user = users.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' not found."));
        RoomMember membership = members.findByRoomAndUser(room, user)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' is not a member of this room."));
        membership.setLastReadAt(Instant.now());
        members.save(membership);
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID roomId, String username) {
        Room room = getRoom(roomId);
        ChatUser user = users.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' not found."));
        RoomMember membership = members.findByRoomAndUser(room, user)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' is not a member of this room."));
        return messages.countUnread(room, membership.getLastReadAt(), username);
    }

    @Transactional(readOnly = true)
    public long memberCount(UUID roomId) {
        return members.countByRoom(getRoom(roomId));
    }

    @Transactional(readOnly = true)
    public long messageCount(UUID roomId) {
        return messages.countByRoom(getRoom(roomId));
    }

    public void deleteRoom(UUID roomId, String requestedBy) {
        Room room = getRoom(roomId);
        if (!isAdmin(roomId, requestedBy) && !room.getCreatedBy().equals(requestedBy)) {
            throw new ChatException(403, "Only a room admin can delete the room.");
        }
        rooms.delete(room);
    }
}
