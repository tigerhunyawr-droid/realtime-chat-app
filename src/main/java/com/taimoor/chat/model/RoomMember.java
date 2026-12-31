package com.taimoor.chat.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/**
 * Membership of a user in a room, plus the read watermark used for unread
 * counts: {@code lastReadAt} is the instant the user last marked the room
 * read; messages after it (from other people) count as unread.
 */
@Entity
@Table(name = "room_members",
        uniqueConstraints = @UniqueConstraint(columnNames = {"room_id", "user_id"}))
public class RoomMember {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private ChatUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MemberRole role;

    @Column(nullable = false)
    private Instant joinedAt;

    @Column(nullable = false)
    private Instant lastReadAt;

    protected RoomMember() {
    }

    public RoomMember(Room room, ChatUser user, MemberRole role) {
        this.id = UUID.randomUUID();
        this.room = room;
        this.user = user;
        this.role = role;
        this.joinedAt = Instant.now();
        // Joining counts as having read everything so far.
        this.lastReadAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Room getRoom() { return room; }
    public ChatUser getUser() { return user; }
    public MemberRole getRole() { return role; }
    public void setRole(MemberRole role) { this.role = role; }
    public Instant getJoinedAt() { return joinedAt; }
    public Instant getLastReadAt() { return lastReadAt; }
    public void setLastReadAt(Instant lastReadAt) { this.lastReadAt = lastReadAt; }
}
