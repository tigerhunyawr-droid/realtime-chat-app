package com.taimoor.chat.repository;

import com.taimoor.chat.model.ChatUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatUserRepository extends JpaRepository<ChatUser, UUID> {
    Optional<ChatUser> findByUsername(String username);
    boolean existsByUsername(String username);
}
