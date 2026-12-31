package com.taimoor.chat.controller;

import com.taimoor.chat.dto.MessageResponse;
import com.taimoor.chat.dto.PageResponse;
import com.taimoor.chat.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/search")
@Tag(name = "Search", description = "Full-text search across messages.")
public class SearchController {

    private final MessageService messages;

    public SearchController(MessageService messages) {
        this.messages = messages;
    }

    @GetMapping
    @Operation(summary = "Search messages by text (public). Filter by room or sender.")
    public PageResponse<MessageResponse> search(
            @RequestParam(name = "q") String query,
            @RequestParam(name = "roomId", required = false) UUID roomId,
            @RequestParam(name = "sender", required = false) String sender,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return PageResponse.from(messages.search(query, roomId, sender,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }
}
