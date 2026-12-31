package com.taimoor.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taimoor.chat.dto.RoomRequest;
import com.taimoor.chat.model.MemberRole;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomMember;
import com.taimoor.chat.model.RoomType;
import com.taimoor.chat.repository.ChatUserRepository;
import com.taimoor.chat.repository.MessageRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class RoomServiceTest {

    @Autowired
    private RoomService rooms;
    @Autowired
    private UserService users;
    @Autowired
    private MessageService messages;
    @Autowired
    private ChatUserRepository userRepository;
    @Autowired
    private MessageRepository messageRepository;

    private static String uniqueName(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private String createUser() {
        return users.createUser(
                new com.taimoor.chat.dto.UserRequest(uniqueName("u"), null, null)).getUsername();
    }

    private Room createRoom(String creator, RoomType type) {
        return rooms.createRoom(new RoomRequest("Room " + UUID.randomUUID().toString().substring(0, 6),
                "desc", type, creator));
    }

    @Test
    void createRoomMakesCreatorAdminMember() {
        String creator = createUser();
        Room room = createRoom(creator, RoomType.PUBLIC);
        assertNotNull(room.getId());
        assertEquals(1, rooms.memberCount(room.getId()));
        assertTrue(rooms.isAdmin(room.getId(), creator));
    }

    @Test
    void createRoomWithUnknownCreatorIsNotFound() {
        assertThrows(ResourceNotFoundException.class, () ->
                rooms.createRoom(new RoomRequest("X", null, RoomType.PUBLIC, "ghost-" + UUID.randomUUID())));
    }

    @Test
    void createRoomDefaultsToPublic() {
        String creator = createUser();
        Room room = rooms.createRoom(new RoomRequest("NoType", null, null, creator));
        assertEquals(RoomType.PUBLIC, room.getType());
    }

    @Test
    void listRoomsFiltersByTypeAndSearch() {
        String creator = createUser();
        String marker = UUID.randomUUID().toString().substring(0, 6);
        rooms.createRoom(new RoomRequest("Searchable " + marker, null, RoomType.PUBLIC, creator));
        rooms.createRoom(new RoomRequest("Other " + marker, null, RoomType.PRIVATE, creator));
        var byType = rooms.listRooms(RoomType.PRIVATE, null, PageRequest.of(0, 50));
        assertTrue(byType.getContent().stream().allMatch(r -> r.getType() == RoomType.PRIVATE));
        var bySearch = rooms.listRooms(null, "Searchable " + marker, PageRequest.of(0, 50));
        assertEquals(1, bySearch.getTotalElements());
    }

    @Test
    void privateRoomRequiresMembershipToRead() {
        String creator = createUser();
        String outsider = createUser();
        Room room = createRoom(creator, RoomType.PRIVATE);
        ChatException ex = assertThrows(ChatException.class,
                () -> rooms.requireReadable(room.getId(), outsider));
        assertEquals(403, ex.getStatus());
        rooms.requireReadable(room.getId(), creator);
    }

    @Test
    void joinPublicRoomWorksButPrivateRoomRefuses() {
        String creator = createUser();
        String joiner = createUser();
        Room pub = createRoom(creator, RoomType.PUBLIC);
        RoomMember member = rooms.joinRoom(pub.getId(), joiner);
        assertEquals(MemberRole.MEMBER, member.getRole());
        assertTrue(rooms.isMember(pub.getId(), joiner));

        Room priv = createRoom(creator, RoomType.PRIVATE);
        ChatException ex = assertThrows(ChatException.class,
                () -> rooms.joinRoom(priv.getId(), joiner));
        assertEquals(403, ex.getStatus());
    }

    @Test
    void addMemberTwiceIsConflict() {
        String creator = createUser();
        String member = createUser();
        Room room = createRoom(creator, RoomType.PRIVATE);
        rooms.addMember(room.getId(), member, MemberRole.MEMBER);
        ChatException ex = assertThrows(ChatException.class,
                () -> rooms.addMember(room.getId(), member, MemberRole.MEMBER));
        assertEquals(409, ex.getStatus());
    }

    @Test
    void nonAdminCannotRemoveOtherMembers() {
        String creator = createUser();
        String memberA = createUser();
        String memberB = createUser();
        Room room = createRoom(creator, RoomType.PUBLIC);
        rooms.joinRoom(room.getId(), memberA);
        rooms.joinRoom(room.getId(), memberB);
        ChatException ex = assertThrows(ChatException.class,
                () -> rooms.removeMember(room.getId(), memberB, memberA));
        assertEquals(403, ex.getStatus());
    }

    @Test
    void adminCanRemoveMemberAndMemberCanLeave() {
        String creator = createUser();
        String member = createUser();
        Room room = createRoom(creator, RoomType.PUBLIC);
        rooms.joinRoom(room.getId(), member);
        rooms.removeMember(room.getId(), member, creator);
        assertFalse(rooms.isMember(room.getId(), member));
        rooms.joinRoom(room.getId(), member);
        rooms.removeMember(room.getId(), member, member);
        assertFalse(rooms.isMember(room.getId(), member));
    }

    @Test
    void unreadCountClearsAfterMarkRead() {
        String creator = createUser();
        String reader = createUser();
        Room room = createRoom(creator, RoomType.PUBLIC);
        rooms.joinRoom(room.getId(), reader);
        messages.sendMessage(room.getId(), creator, "hello " + UUID.randomUUID());
        messages.sendMessage(room.getId(), creator, "again " + UUID.randomUUID());
        assertEquals(2, rooms.unreadCount(room.getId(), reader));
        rooms.markRead(room.getId(), reader);
        assertEquals(0, rooms.unreadCount(room.getId(), reader));
    }

    @Test
    void ownMessagesDoNotCountAsUnread() {
        String creator = createUser();
        Room room = createRoom(creator, RoomType.PUBLIC);
        messages.sendMessage(room.getId(), creator, "self " + UUID.randomUUID());
        assertEquals(0, rooms.unreadCount(room.getId(), creator));
    }

    @Test
    void deleteRoomRequiresAdmin() {
        String creator = createUser();
        String member = createUser();
        Room room = createRoom(creator, RoomType.PUBLIC);
        rooms.joinRoom(room.getId(), member);
        ChatException ex = assertThrows(ChatException.class,
                () -> rooms.deleteRoom(room.getId(), member));
        assertEquals(403, ex.getStatus());
        rooms.deleteRoom(room.getId(), creator);
        assertThrows(ResourceNotFoundException.class, () -> rooms.getRoom(room.getId()));
    }

    @Test
    void messageCountTracksSends() {
        String creator = createUser();
        Room room = createRoom(creator, RoomType.PUBLIC);
        assertEquals(0, rooms.messageCount(room.getId()));
        messages.sendMessage(room.getId(), creator, "one " + UUID.randomUUID());
        assertEquals(1, rooms.messageCount(room.getId()));
        assertEquals(1, messageRepository.countByRoom(room));
    }
}
