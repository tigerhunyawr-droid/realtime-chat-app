package com.taimoor.chat.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A chat user profile. Users are identified by a unique username; the
 * display name and avatar colour are what other people see in the UI.
 * Profiles are created through the REST API or automatically on the first
 * WebSocket connect with a new username.
 */
@Entity
@Table(name = "chat_users")
public class ChatUser {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 30)
    private String username;

    @Column(nullable = false, length = 60)
    private String displayName;

    @Column(nullable = false, length = 7)
    private String colour;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ChatUser() {
    }

    public ChatUser(String username, String displayName, String colour) {
        this.id = UUID.randomUUID();
        this.username = username;
        this.displayName = displayName;
        this.colour = colour;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getColour() { return colour; }
    public void setColour(String colour) { this.colour = colour; }
    public Instant getCreatedAt() { return createdAt; }
}
