package com.taimoor.chat.controller;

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
class SearchAdminPresenceTest {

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

    @Test
    void duplicateUsernameIs409() throws Exception {
        String name = uniqueName("dup");
        createUser(name);
        mockMvc.perform(post("/api/v1/users")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", name))))
                .andExpect(status().isConflict());
    }

    @Test
    void getAndUpdateUserProfile() throws Exception {
        String name = uniqueName("prof");
        createUser(name);
        mockMvc.perform(get("/api/v1/users/" + name))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(name));
        mockMvc.perform(patch("/api/v1/users/" + name)
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", name, "displayName", "New Name", "colour", "#00FF00"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("New Name"))
                .andExpect(jsonPath("$.colour").value("#00FF00"));
    }

    @Test
    void adminStatsRequireKeyAndReportTotals() throws Exception {
        mockMvc.perform(get("/api/v1/admin/stats"))
                .andExpect(status().isUnauthorized());
        String user = createUser(uniqueName("admin"));
        String roomId = createRoom(user);
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/messages")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "senderUsername", user, "content", "hello"))))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/admin/stats").header("X-API-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").isNumber())
                // Other tests (notably the STOMP integration test) commit data
                // into the same test database, so assert "at least" here.
                .andExpect(jsonPath("$.totalMessages").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.messagesToday").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.topRooms[0].messageCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    }

    @Test
    void heartbeatMakesUserOnline() throws Exception {
        String user = createUser(uniqueName("beat"));
        String roomId = createRoom(user);
        mockMvc.perform(post("/api/v1/presence/heartbeat")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", user, "roomId", roomId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onlineUsernames[0]").value(user));
        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/presence"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onlineUsernames[0]").value(user));
        mockMvc.perform(get("/api/v1/presence/online"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void heartbeatWithoutUsernameIs400() throws Exception {
        String user = createUser(uniqueName("beat"));
        String roomId = createRoom(user);
        mockMvc.perform(post("/api/v1/presence/heartbeat")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("roomId", roomId))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void actuatorHealthIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void swaggerDocsArePublic() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Real-Time Chat API"));
    }
}
