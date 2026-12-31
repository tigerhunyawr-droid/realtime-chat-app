package com.taimoor.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.taimoor.chat.config.ChatProperties;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TypingServiceTest {

    private TypingService serviceWithTimeout(int seconds) {
        ChatProperties properties = new ChatProperties();
        properties.setTypingTimeoutSeconds(seconds);
        return new TypingService(properties);
    }

    @Test
    void typingUserIsListed() {
        TypingService service = serviceWithTimeout(5);
        UUID room = UUID.randomUUID();
        service.setTyping(room, "alice", true);
        assertEquals(List.of("alice"), service.typingUsers(room, "bob"));
    }

    @Test
    void requesterIsExcludedFromTypingList() {
        TypingService service = serviceWithTimeout(5);
        UUID room = UUID.randomUUID();
        service.setTyping(room, "alice", true);
        service.setTyping(room, "bob", true);
        assertEquals(List.of("bob"), service.typingUsers(room, "alice"));
    }

    @Test
    void stoppingTypingRemovesUser() {
        TypingService service = serviceWithTimeout(5);
        UUID room = UUID.randomUUID();
        service.setTyping(room, "alice", true);
        service.setTyping(room, "alice", false);
        assertEquals(List.of(), service.typingUsers(room, "bob"));
    }

    @Test
    void typingExpiresAfterTimeout() throws InterruptedException {
        TypingService service = serviceWithTimeout(1);
        UUID room = UUID.randomUUID();
        service.setTyping(room, "alice", true);
        assertEquals(List.of("alice"), service.typingUsers(room, "bob"));
        Thread.sleep(1100);
        assertEquals(List.of(), service.typingUsers(room, "bob"));
    }

    @Test
    void typingIsScopedPerRoom() {
        TypingService service = serviceWithTimeout(5);
        UUID roomA = UUID.randomUUID();
        UUID roomB = UUID.randomUUID();
        service.setTyping(roomA, "alice", true);
        assertEquals(List.of(), service.typingUsers(roomB, "bob"));
    }

    @Test
    void multipleTypersAreSorted() {
        TypingService service = serviceWithTimeout(5);
        UUID room = UUID.randomUUID();
        service.setTyping(room, "zoe", true);
        service.setTyping(room, "alice", true);
        assertEquals(List.of("alice", "zoe"), service.typingUsers(room, "bob"));
    }
}
