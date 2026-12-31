package com.taimoor.chat.repository;

import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomRepository extends JpaRepository<Room, UUID> {

    Page<Room> findByType(RoomType type, Pageable pageable);

    @Query("SELECT r FROM Room r WHERE LOWER(r.name) LIKE LOWER(CONCAT('%', :query, '%'))")
    Page<Room> searchByName(@Param("query") String query, Pageable pageable);
}
