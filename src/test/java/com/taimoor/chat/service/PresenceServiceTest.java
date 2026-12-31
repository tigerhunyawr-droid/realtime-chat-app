package com.taimoor.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taimoor.chat.config.ChatProperties;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PresenceServiceTest {

    private PresenceService serviceWithTimeout(int seconds) {
        ChatProperties properties = new ChatProperties();
        properties.setPresenceTimeoutSeconds(seconds);
        return new PresenceService(properties);
    }

    @Test
    void heartbeatMakesUserOnlineInRoom() {
        PresenceService service = serviceWithTimeout(30);
        UUID room = UUID.randomUUID();
        service.heartbeat(room, "alice");
        assertEquals(List.of("alice"), service.onlineUsers(room));
        assertTrue(service.isOnline(room, "alice"));
    }

    @Test
    void onlineUsersAreSorted() {
        PresenceService service = serviceWithTimeout(30);
        UUID room = UUID.randomUUID();
        service.heartbeat(room, "zoe");
        service.heartbeat(room, "alice");
        service.heartbeat(room, "mike");
        assertEquals(List.of("alice", "mike", "zoe"), service.onlineUsers(room));
    }

    @Test
    void presenceIsScopedPerRoom() {
        PresenceService service = serviceWithTimeout(30);
        UUID roomA = UUID.randomUUID();
        UUID roomB = UUID.randomUUID();
        service.heartbeat(roomA, "alice");
        assertEquals(List.of(), service.onlineUsers(roomB));
        assertFalse(service.isOnline(roomB, "alice"));
    }

    @Test
    void userExpiresAfterTimeout() throws InterruptedException {
        PresenceService service = serviceWithTimeout(1);
        UUID room = UUID.randomUUID();
        service.heartbeat(room, "alice");
        assertTrue(service.isOnline(room, "alice"));
        Thread.sleep(1100);
        assertEquals(List.of(), service.onlineUsers(room));
        assertFalse(service.isOnline(room, "alice"));
    }

    @Test
    void globalOnlineSpansRooms() {
        PresenceService service = serviceWithTimeout(30);
        service.heartbeat(UUID.randomUUID(), "alice");
        service.heartbeat(UUID.randomUUID(), "bob");
        assertEquals(List.of("alice", "bob"), service.onlineUsersGlobal());
    }

    @Test
    void removeUserClearsEveryRoom() {
        PresenceService service = serviceWithTimeout(30);
        UUID roomA = UUID.randomUUID();
        UUID roomB = UUID.randomUUID();
        service.heartbeat(roomA, "alice");
        service.heartbeat(roomB, "alice");
        service.heartbeat(roomA, "bob");
        service.removeUser("alice");
        assertEquals(List.of("bob"), service.onlineUsers(roomA));
        assertEquals(List.of(), service.onlineUsers(roomB));
        assertEquals(List.of("bob"), service.onlineUsersGlobal());
    }

    @Test
    void emptyRoomHasNoOnlineUsers() {
        PresenceService service = serviceWithTimeout(30);
        assertEquals(List.of(), service.onlineUsers(UUID.randomUUID()));
        assertEquals(List.of(), service.onlineUsersGlobal());
    }
}
