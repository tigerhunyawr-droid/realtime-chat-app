package com.taimoor.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taimoor.chat.dto.UserRequest;
import com.taimoor.chat.model.ChatUser;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class UserServiceTest {

    @Autowired
    private UserService users;

    private static String uniqueName(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    @Test
    void createUserWithDefaults() {
        ChatUser user = users.createUser(new UserRequest(uniqueName("u"), null, null));
        assertNotNull(user.getId());
        assertEquals(user.getUsername(), user.getDisplayName());
        assertTrue(user.getColour().matches("^#[0-9A-Fa-f]{6}$"));
        assertNotNull(user.getCreatedAt());
    }

    @Test
    void createUserKeepsGivenDisplayNameAndColour() {
        String name = uniqueName("u");
        ChatUser user = users.createUser(new UserRequest(name, "  Dana  ", "#123ABC"));
        assertEquals("Dana", user.getDisplayName());
        assertEquals("#123ABC", user.getColour());
    }

    @Test
    void duplicateUsernameIsConflict() {
        String name = uniqueName("dup");
        users.createUser(new UserRequest(name, null, null));
        ChatException ex = assertThrows(ChatException.class,
                () -> users.createUser(new UserRequest(name, null, null)));
        assertEquals(409, ex.getStatus());
    }

    @Test
    void ensureUserIsIdempotent() {
        String name = uniqueName("ens");
        ChatUser first = users.ensureUser(name);
        ChatUser second = users.ensureUser(name);
        assertEquals(first.getId(), second.getId());
    }

    @Test
    void getByUsernameThrowsWhenMissing() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> users.getByUsername("nobody-" + UUID.randomUUID()));
        assertEquals(404, ex.getStatus());
    }

    @Test
    void updateUserChangesDisplayNameAndColour() {
        String name = uniqueName("upd");
        users.createUser(new UserRequest(name, "Old", "#111111"));
        ChatUser updated = users.updateUser(name, new UserRequest(name, "New Name", "#222222"));
        assertEquals("New Name", updated.getDisplayName());
        assertEquals("#222222", updated.getColour());
    }

    @Test
    void updateIgnoresBlankDisplayName() {
        String name = uniqueName("upd");
        users.createUser(new UserRequest(name, "Keep Me", "#111111"));
        ChatUser updated = users.updateUser(name, new UserRequest(name, "   ", null));
        assertEquals("Keep Me", updated.getDisplayName());
    }

    @Test
    void colourPickerIsDeterministicAndInPalette() {
        String name = uniqueName("col");
        assertEquals(UserService.pickColour(name), UserService.pickColour(name));
        assertTrue(UserService.defaultColours().contains(UserService.pickColour(name)));
    }
}
