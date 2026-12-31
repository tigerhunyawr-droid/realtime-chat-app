package com.taimoor.chat.dto;

import java.util.List;
import java.util.UUID;

/** Presence snapshot broadcast on /topic/rooms/{roomId}/presence. */
public record PresenceMessage(UUID roomId, List<String> onlineUsernames) {
}
