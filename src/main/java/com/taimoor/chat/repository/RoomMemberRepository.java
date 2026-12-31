package com.taimoor.chat.repository;

import com.taimoor.chat.model.ChatUser;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomMemberRepository extends JpaRepository<RoomMember, UUID> {
    Optional<RoomMember> findByRoomAndUser(Room room, ChatUser user);
    boolean existsByRoomAndUser(Room room, ChatUser user);
    List<RoomMember> findByRoom(Room room);
    List<RoomMember> findByUser(ChatUser user);
    long countByRoom(Room room);
}
