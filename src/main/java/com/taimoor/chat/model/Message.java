package com.taimoor.chat.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A chat message. Deletes are soft: {@code deleted} is set and the content
 * is replaced with a placeholder, so history and reply context stay intact.
 */
@Entity
@Table(name = "messages")
public class Message {

    public static final String DELETED_PLACEHOLDER = "[deleted]";

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private ChatUser sender;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(nullable = false)
    private boolean deleted;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant editedAt;

    private Instant deletedAt;

    protected Message() {
    }

    public Message(Room room, ChatUser sender, String content) {
        this.id = UUID.randomUUID();
        this.room = room;
        this.sender = sender;
        this.content = content;
        this.deleted = false;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Room getRoom() { return room; }
    public ChatUser getSender() { return sender; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public boolean isDeleted() { return deleted; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getEditedAt() { return editedAt; }
    public Instant getDeletedAt() { return deletedAt; }

    public void markEdited(String newContent) {
        this.content = newContent;
        this.editedAt = Instant.now();
    }

    public void markDeleted() {
        this.deleted = true;
        this.content = DELETED_PLACEHOLDER;
        this.deletedAt = Instant.now();
    }
}
