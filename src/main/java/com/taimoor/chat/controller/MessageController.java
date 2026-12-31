package com.taimoor.chat.controller;

import com.taimoor.chat.config.ChatProperties;
import com.taimoor.chat.dto.EditMessageRequest;
import com.taimoor.chat.dto.MessageRequest;
import com.taimoor.chat.dto.MessageResponse;
import com.taimoor.chat.dto.PageResponse;
import com.taimoor.chat.dto.ReactionRequest;
import com.taimoor.chat.dto.ReactionResponse;
import com.taimoor.chat.model.Message;
import com.taimoor.chat.service.MessageService;
import com.taimoor.chat.service.RateLimitException;
import com.taimoor.chat.service.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Messages", description = "Message history, send/edit/delete, and reactions.")
public class MessageController {

    private final MessageService messages;
    private final RateLimiter rateLimiter;
    private final ChatProperties properties;

    public MessageController(MessageService messages, RateLimiter rateLimiter,
                             ChatProperties properties) {
        this.messages = messages;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
    }

    @GetMapping("/rooms/{roomId}/messages")
    @Operation(summary = "Message history of a room, newest first (public).")
    public PageResponse<MessageResponse> history(
            @PathVariable("roomId") UUID roomId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {
        return PageResponse.from(messages.history(roomId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }

    @PostMapping("/rooms/{roomId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send a message via REST (rate limited). Live clients use the WebSocket instead.")
    public MessageResponse sendMessage(@PathVariable("roomId") UUID roomId,
                                       @Valid @RequestBody MessageRequest request) {
        String key = "send:" + request.senderUsername() + ":" + roomId;
        int limit = properties.getRateLimitPerMinute();
        if (!rateLimiter.tryAcquire(key, limit)) {
            throw new RateLimitException(rateLimiter.retryAfterSeconds(key, limit));
        }
        Message saved = messages.sendMessage(roomId, request.senderUsername(), request.content());
        return messages.toResponse(saved.getId());
    }

    @PatchMapping("/messages/{messageId}")
    @Operation(summary = "Edit your own message (not a deleted one).")
    public MessageResponse editMessage(@PathVariable("messageId") UUID messageId,
                                       @Valid @RequestBody EditMessageRequest request) {
        Message edited = messages.editMessage(messageId, request.username(), request.content());
        return messages.toResponse(edited.getId());
    }

    @DeleteMapping("/messages/{messageId}")
    @Operation(summary = "Soft-delete your own message.")
    public MessageResponse deleteMessage(@PathVariable("messageId") UUID messageId,
                                         @RequestParam(name = "username") String username) {
        Message deleted = messages.deleteMessage(messageId, username);
        return messages.toResponse(deleted.getId());
    }

    @PostMapping("/messages/{messageId}/reactions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an emoji reaction (idempotent per user + emoji).")
    public List<ReactionResponse> addReaction(@PathVariable("messageId") UUID messageId,
                                              @Valid @RequestBody ReactionRequest request) {
        messages.addReaction(messageId, request.username(), request.emoji());
        return messages.reactionsFor(messages.getMessage(messageId));
    }

    @DeleteMapping("/messages/{messageId}/reactions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove your emoji reaction.")
    public void removeReaction(@PathVariable("messageId") UUID messageId,
                               @RequestParam(name = "username") String username,
                               @RequestParam(name = "emoji") String emoji) {
        messages.removeReaction(messageId, username, emoji);
    }
}
