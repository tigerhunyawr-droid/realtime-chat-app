package com.taimoor.chat.service;

import com.taimoor.chat.dto.UserRequest;
import com.taimoor.chat.model.ChatUser;
import com.taimoor.chat.repository.ChatUserRepository;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** User profiles: create, read, update, and first-connect auto-create. */
@Service
@Transactional
public class UserService {

    private static final List<String> DEFAULT_COLOURS = List.of(
            "#4F46E5", "#059669", "#DC2626", "#D97706", "#7C3AED", "#0891B2", "#DB2777");

    private final ChatUserRepository users;

    public UserService(ChatUserRepository users) {
        this.users = users;
    }

    public ChatUser createUser(UserRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ChatException(409, "Username '" + request.username() + "' is already taken.");
        }
        String displayName = request.displayName() == null || request.displayName().isBlank()
                ? request.username() : request.displayName().strip();
        String colour = request.colour() == null || request.colour().isBlank()
                ? pickColour(request.username()) : request.colour();
        return users.save(new ChatUser(request.username(), displayName, colour));
    }

    /** Create the profile if it does not exist yet (first WebSocket connect). */
    public ChatUser ensureUser(String username) {
        return users.findByUsername(username)
                .orElseGet(() -> users.save(
                        new ChatUser(username, username, pickColour(username))));
    }

    @Transactional(readOnly = true)
    public ChatUser getByUsername(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User '" + username + "' not found."));
    }

    @Transactional(readOnly = true)
    public Page<ChatUser> listUsers(Pageable pageable) {
        return users.findAll(pageable);
    }

    public ChatUser updateUser(String username, UserRequest request) {
        ChatUser user = getByUsername(username);
        if (request.displayName() != null && !request.displayName().isBlank()) {
            user.setDisplayName(request.displayName().strip());
        }
        if (request.colour() != null && !request.colour().isBlank()) {
            user.setColour(request.colour());
        }
        return users.save(user);
    }

    /** Deterministic colour per username so a profile keeps its colour. */
    static String pickColour(String username) {
        int index = Math.abs(username.hashCode()) % DEFAULT_COLOURS.size();
        return DEFAULT_COLOURS.get(index);
    }

    /** Visible for tests: the palette the picker draws from. */
    static List<String> defaultColours() {
        return DEFAULT_COLOURS;
    }
}
