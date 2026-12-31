package com.taimoor.chat.repository;

import com.taimoor.chat.model.Message;
import com.taimoor.chat.model.Room;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    Page<Message> findByRoomOrderByCreatedAtDesc(Room room, Pageable pageable);

    Page<Message> findByRoomAndCreatedAtBeforeOrderByCreatedAtDesc(
            Room room, Instant before, Pageable pageable);

    long countByRoom(Room room);

    long countByCreatedAtAfter(Instant after);

    /** Unread = not deleted, sent after the watermark, by someone else. */
    @Query("SELECT COUNT(m) FROM Message m WHERE m.room = :room AND m.createdAt > :after"
            + " AND m.deleted = false AND m.sender.username <> :username")
    long countUnread(@Param("room") Room room, @Param("after") Instant after,
                     @Param("username") String username);

    @Query("SELECT m FROM Message m WHERE m.deleted = false"
            + " AND LOWER(m.content) LIKE LOWER(CONCAT('%', :query, '%'))"
            + " AND (:room IS NULL OR m.room = :room)"
            + " AND (:sender IS NULL OR m.sender.username = :sender)"
            + " ORDER BY m.createdAt DESC")
    Page<Message> search(@Param("query") String query, @Param("room") Room room,
                         @Param("sender") String sender, Pageable pageable);

    /** Top rooms by message volume, newest first within the count. */
    @Query("SELECT m.room.id, COUNT(m) AS c FROM Message m GROUP BY m.room.id ORDER BY c DESC")
    Page<Object[]> topRoomIds(Pageable pageable);

    long countByRoomAndCreatedAtAfter(Room room, Instant after);
}
