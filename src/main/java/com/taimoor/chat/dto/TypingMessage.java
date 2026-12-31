package com.taimoor.chat.dto;

/** Typing indicator broadcast on /topic/rooms/{roomId}/typing. */
public record TypingMessage(String username, boolean typing) {
}
