package com.taimoor.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taimoor.chat.dto.ReactionResponse;
import com.taimoor.chat.dto.UserRequest;
import com.taimoor.chat.model.Message;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class MessageServiceTest {

    @Autowired
    private MessageService messages;
    @Autowired
    private UserService users;
    @Autowired
    private RoomService rooms;

    private static String uniqueName(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private String createUser() {
        return users.createUser(new UserRequest(uniqueName("u"), null, null)).getUsername();
    }

    private Room createRoom(String creator) {
        return rooms.createRoom(new com.taimoor.chat.dto.RoomRequest(
                "Room " + UUID.randomUUID().toString().substring(0, 6), null, RoomType.PUBLIC, creator));
    }

    @Test
    void sendMessageSavesWithSenderAndRoom() {
        String sender = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "Hello world");
        assertNotNull(message.getId());
        assertEquals("Hello world", message.getContent());
        assertFalse(message.isDeleted());
        assertNotNull(message.getCreatedAt());
    }

    @Test
    void sendToUnknownRoomIsNotFound() {
        String sender = createUser();
        assertThrows(ResourceNotFoundException.class, () ->
                messages.sendMessage(UUID.randomUUID(), sender, "hi"));
    }

    @Test
    void sendFromUnknownUserIsNotFound() {
        String sender = createUser();
        Room room = createRoom(sender);
        assertThrows(ResourceNotFoundException.class, () ->
                messages.sendMessage(room.getId(), "ghost-" + UUID.randomUUID(), "hi"));
    }

    @Test
    void blankContentIsRejected() {
        String sender = createUser();
        Room room = createRoom(sender);
        assertThrows(ValidationException.class, () ->
                messages.sendMessage(room.getId(), sender, "   "));
    }

    @Test
    void overlongContentIsRejected() {
        String sender = createUser();
        Room room = createRoom(sender);
        assertThrows(ValidationException.class, () ->
                messages.sendMessage(room.getId(), sender, "x".repeat(2001)));
    }

    @Test
    void historyIsNewestFirst() {
        String sender = createUser();
        Room room = createRoom(sender);
        messages.sendMessage(room.getId(), sender, "first-" + UUID.randomUUID());
        messages.sendMessage(room.getId(), sender, "second-" + UUID.randomUUID());
        var page = messages.history(room.getId(), PageRequest.of(0, 10));
        assertEquals(2, page.getTotalElements());
        assertTrue(page.getContent().get(0).createdAt()
                .compareTo(page.getContent().get(1).createdAt()) >= 0);
    }

    @Test
    void searchFindsByTextCaseInsensitively() {
        String sender = createUser();
        Room room = createRoom(sender);
        String marker = "Zebra" + UUID.randomUUID().toString().substring(0, 6);
        messages.sendMessage(room.getId(), sender, "talking about " + marker);
        messages.sendMessage(room.getId(), sender, "something else");
        var page = messages.search(marker.toLowerCase(), null, null, PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
        assertTrue(page.getContent().get(0).content().contains(marker));
    }

    @Test
    void searchFiltersByRoomAndSender() {
        String sender = createUser();
        String other = createUser();
        Room roomA = createRoom(sender);
        Room roomB = createRoom(sender);
        String marker = "Mango" + UUID.randomUUID().toString().substring(0, 6);
        messages.sendMessage(roomA.getId(), sender, marker + " in A");
        messages.sendMessage(roomB.getId(), other, marker + " in B");
        assertEquals(1, messages.search(marker, roomA.getId(), null, PageRequest.of(0, 10)).getTotalElements());
        assertEquals(1, messages.search(marker, null, other, PageRequest.of(0, 10)).getTotalElements());
    }

    @Test
    void searchWithBlankQueryIsRejected() {
        assertThrows(ValidationException.class, () ->
                messages.search("  ", null, null, PageRequest.of(0, 10)));
    }

    @Test
    void editBySenderUpdatesContentAndEditedAt() {
        String sender = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "original");
        Message edited = messages.editMessage(message.getId(), sender, "edited text");
        assertEquals("edited text", edited.getContent());
        assertNotNull(edited.getEditedAt());
    }

    @Test
    void editByOtherUserIsForbidden() {
        String sender = createUser();
        String other = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "mine");
        ChatException ex = assertThrows(ChatException.class,
                () -> messages.editMessage(message.getId(), other, "hacked"));
        assertEquals(403, ex.getStatus());
    }

    @Test
    void deleteIsSoftAndSecondDeleteIsConflict() {
        String sender = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "bye");
        Message deleted = messages.deleteMessage(message.getId(), sender);
        assertTrue(deleted.isDeleted());
        assertEquals(Message.DELETED_PLACEHOLDER, deleted.getContent());
        assertNotNull(deleted.getDeletedAt());
        ChatException ex = assertThrows(ChatException.class,
                () -> messages.deleteMessage(message.getId(), sender));
        assertEquals(409, ex.getStatus());
    }

    @Test
    void editDeletedMessageIsConflict() {
        String sender = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "bye");
        messages.deleteMessage(message.getId(), sender);
        assertThrows(ChatException.class,
                () -> messages.editMessage(message.getId(), sender, "back"));
    }

    @Test
    void reactionsGroupByEmojiWithUsernames() {
        String sender = createUser();
        String reactor = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "react to me");
        messages.addReaction(message.getId(), reactor, "👍");
        messages.addReaction(message.getId(), sender, "👍");
        messages.addReaction(message.getId(), reactor, "❤️");
        List<ReactionResponse> reactions = messages.reactionsFor(message);
        assertEquals(2, reactions.size());
        ReactionResponse thumbsUp = reactions.stream()
                .filter(r -> r.emoji().equals("👍")).findFirst().orElseThrow();
        assertEquals(2, thumbsUp.count());
        assertTrue(thumbsUp.usernames().contains(reactor));
    }

    @Test
    void duplicateReactionIsIdempotent() {
        String sender = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "once");
        messages.addReaction(message.getId(), sender, "🔥");
        messages.addReaction(message.getId(), sender, "🔥");
        assertEquals(1, messages.reactionsFor(message).get(0).count());
    }

    @Test
    void removeReactionDropsIt() {
        String sender = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "remove me");
        messages.addReaction(message.getId(), sender, "👍");
        messages.removeReaction(message.getId(), sender, "👍");
        assertEquals(List.of(), messages.reactionsFor(message));
    }

    @Test
    void reactToDeletedMessageIsConflict() {
        String sender = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "gone");
        messages.deleteMessage(message.getId(), sender);
        ChatException ex = assertThrows(ChatException.class,
                () -> messages.addReaction(message.getId(), sender, "👍"));
        assertEquals(409, ex.getStatus());
    }

    @Test
    void toResponseIncludesReactions() {
        String sender = createUser();
        Room room = createRoom(sender);
        Message message = messages.sendMessage(room.getId(), sender, "with reactions");
        messages.addReaction(message.getId(), sender, "🎉");
        var response = messages.toResponse(message);
        assertEquals(1, response.reactions().size());
        assertEquals("🎉", response.reactions().get(0).emoji());
        assertEquals(sender, response.senderUsername());
    }
}
