package com.taimoor.chat.dto;

import java.util.List;

public record ReactionResponse(String emoji, long count, List<String> usernames) {
}
