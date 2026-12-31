package com.taimoor.chat.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taimoor.chat.model.ChatUser;
import com.taimoor.chat.model.Message;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

@DataJpaTest
class MessageRepositoryTest {

    @Autowired
    private MessageRepository messages;
    @Autowired
    private TestEntityManager entityManager;

    private ChatUser user(String name) {
        ChatUser user = new ChatUser(name, name, "#111111");
        entityManager.persist(user);
        return user;
    }

    private Room room(String creator) {
        Room room = new Room("Room " + UUID.randomUUID().toString().substring(0, 6),
                null, RoomType.PUBLIC, creator);
        entityManager.persist(room);
        return room;
    }

    @Test
    void historyIsNewestFirst() throws InterruptedException {
        ChatUser sender = user("hist-" + UUID.randomUUID().toString().substring(0, 8));
        Room room = room(sender.getUsername());
        entityManager.persist(new Message(room, sender, "one"));
        // Timestamps have millisecond precision; separate the two sends so
        // the ordering assertion is deterministic.
        Thread.sleep(10);
        entityManager.persist(new Message(room, sender, "two"));
        var page = messages.findByRoomOrderByCreatedAtDesc(room, PageRequest.of(0, 10));
        assertEquals(2, page.getTotalElements());
        assertEquals("two", page.getContent().get(0).getContent());
    }

    @Test
    void countUnreadIgnoresOwnMessagesAndDeleted() {
        ChatUser alice = user("al-" + UUID.randomUUID().toString().substring(0, 8));
        ChatUser bob = user("bo-" + UUID.randomUUID().toString().substring(0, 8));
        Room room = room(alice.getUsername());
        Instant watermark = Instant.now();
        entityManager.persist(new Message(room, alice, "from alice"));
        Message deleted = new Message(room, alice, "will be deleted");
        deleted.markDeleted();
        entityManager.persist(deleted);
        entityManager.persist(new Message(room, bob, "from bob"));
        entityManager.flush();
        // 1 unread for bob (alice's message only; bob's own and the deleted one excluded)
        assertEquals(1, messages.countUnread(room, watermark, bob.getUsername()));
        assertEquals(1, messages.countUnread(room, watermark, alice.getUsername()));
    }

    @Test
    void searchMatchesContentCaseInsensitively() {
        ChatUser sender = user("se-" + UUID.randomUUID().toString().substring(0, 8));
        Room room = room(sender.getUsername());
        entityManager.persist(new Message(room, sender, "Hello World"));
        entityManager.persist(new Message(room, sender, "goodbye"));
        var page = messages.search("hello", null, null, PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
    }

    @Test
    void searchExcludesDeletedMessages() {
        ChatUser sender = user("sd-" + UUID.randomUUID().toString().substring(0, 8));
        Room room = room(sender.getUsername());
        Message deleted = new Message(room, sender, "secret word");
        deleted.markDeleted();
        entityManager.persist(deleted);
        var page = messages.search("secret", null, null, PageRequest.of(0, 10));
        assertEquals(0, page.getTotalElements());
    }

    @Test
    void topRoomIdsOrdersByMessageCount() {
        ChatUser sender = user("top-" + UUID.randomUUID().toString().substring(0, 8));
        Room busy = room(sender.getUsername());
        Room quiet = room(sender.getUsername());
        entityManager.persist(new Message(busy, sender, "a"));
        entityManager.persist(new Message(busy, sender, "b"));
        entityManager.persist(new Message(quiet, sender, "c"));
        var top = messages.topRoomIds(PageRequest.of(0, 5));
        assertEquals(2, top.getTotalElements());
        assertEquals(busy.getId(), top.getContent().get(0)[0]);
        assertEquals(2L, ((Number) top.getContent().get(0)[1]).longValue());
        assertTrue(top.getContent().get(1)[1] instanceof Number);
    }
}
