package com.taimoor.chat.repository;

import com.taimoor.chat.model.ChatUser;
import com.taimoor.chat.model.Message;
import com.taimoor.chat.model.MessageReaction;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageReactionRepository extends JpaRepository<MessageReaction, UUID> {
    List<MessageReaction> findByMessage(Message message);
    Optional<MessageReaction> findByMessageAndUserAndEmoji(Message message, ChatUser user, String emoji);
    long countByMessageAndEmoji(Message message, String emoji);
}
