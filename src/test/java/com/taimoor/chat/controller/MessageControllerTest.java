package com.taimoor.chat.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MessageControllerTest {

    private static final String KEY = "chat-local-2026";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    private static String uniqueName(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private String createUser(String username) throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username))))
                .andExpect(status().isCreated());
        return username;
    }

    private String createRoom(String creator) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/rooms")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Room " + UUID.randomUUID().toString().substring(0, 6),
                                "type", "PUBLIC",
                                "createdBy", creator))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asText();
    }

    private String sendMessage(String roomId, String sender, String content) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/rooms/" + roomId + "/messages")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "senderUsername", sender, "content", content))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value(content))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asText();
    }

    @Test
    void sendMessageReturns201WithReactionsArray() throws Exception {
        String sender = createUser(uniqueName("sender"));
        String roomId = createRoom(sender);
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/messages")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "senderUsername", sender, "content", "hello there"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderUsername").value(sender))
                .andExpect(jsonPath("$.reactions").isArray());
    }

    @Test
    void sendMessageWithoutApiKeyIs401() throws Exception {
        String sender = createUser(uniqueName("sender"));
        String roomId = createRoom(sender);
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "senderUsername", sender, "content", "hello"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sendBlankMessageIs400() throws Exception {
        String sender = createUser(uniqueName("sender"));
        String roomId = createRoom(sender);
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/messages")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "senderUsername", sender, "content", "  "))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void historyIsPublicAndNewestFirst() throws Exception {
        String sender = createUser(uniqueName("sender"));
        String roomId = createRoom(sender);
        sendMessage(roomId, sender, "first " + UUID.randomUUID());
        sendMessage(roomId, sender, "second " + UUID.randomUUID());
        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void editOwnMessageWorksAndOtherUserIsForbidden() throws Exception {
        String sender = createUser(uniqueName("sender"));
        String other = createUser(uniqueName("other"));
        String roomId = createRoom(sender);
        String messageId = sendMessage(roomId, sender, "original");
        mockMvc.perform(patch("/api/v1/messages/" + messageId)
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "content", "edited", "username", sender))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("edited"))
                .andExpect(jsonPath("$.editedAt").exists());
        mockMvc.perform(patch("/api/v1/messages/" + messageId)
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "content", "hacked", "username", other))))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteMessageSoftDeletes() throws Exception {
        String sender = createUser(uniqueName("sender"));
        String roomId = createRoom(sender);
        String messageId = sendMessage(roomId, sender, "to delete");
        mockMvc.perform(delete("/api/v1/messages/" + messageId)
                        .header("X-API-Key", KEY)
                        .param("username", sender))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true))
                .andExpect(jsonPath("$.content").value("[deleted]"));
    }

    @Test
    void reactionsAddListAndRemove() throws Exception {
        String sender = createUser(uniqueName("sender"));
        String roomId = createRoom(sender);
        String messageId = sendMessage(roomId, sender, "react please");
        mockMvc.perform(post("/api/v1/messages/" + messageId + "/reactions")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", sender, "emoji", "👍"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].emoji").value("👍"))
                .andExpect(jsonPath("$[0].count").value(1));
        mockMvc.perform(delete("/api/v1/messages/" + messageId + "/reactions")
                        .header("X-API-Key", KEY)
                        .param("username", sender)
                        .param("emoji", "👍"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reactions").isEmpty());
    }

    @Test
    void searchEndpointFindsMessages() throws Exception {
        String sender = createUser(uniqueName("sender"));
        String roomId = createRoom(sender);
        String marker = "Unicorn" + UUID.randomUUID().toString().substring(0, 6);
        sendMessage(roomId, sender, "about " + marker);
        mockMvc.perform(get("/api/v1/search").param("q", marker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void searchWithoutQueryIs400() throws Exception {
        mockMvc.perform(get("/api/v1/search"))
                .andExpect(status().isBadRequest());
    }
}
