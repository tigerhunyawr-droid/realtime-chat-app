package com.taimoor.chat.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
class RoomControllerTest {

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
                        .content(objectMapper.writeValueAsString(
                                Map.of("username", username))))
                .andExpect(status().isCreated());
        return username;
    }

    private String createRoom(String creator, String type) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/rooms")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Room " + UUID.randomUUID().toString().substring(0, 6),
                                "type", type,
                                "createdBy", creator))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asText();
    }

    @Test
    void createRoomReturns201WithCreatorAsAdmin() throws Exception {
        String creator = createUser(uniqueName("creator"));
        String roomId = createRoom(creator, "PUBLIC");
        mockMvc.perform(get("/api/v1/rooms/" + roomId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.createdBy").value(creator));
    }

    @Test
    void createRoomWithoutApiKeyIs401() throws Exception {
        mockMvc.perform(post("/api/v1/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "NoKey", "type", "PUBLIC", "createdBy", "x"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createRoomWithBlankNameIs400() throws Exception {
        String creator = createUser(uniqueName("creator"));
        mockMvc.perform(post("/api/v1/rooms")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", " ", "type", "PUBLIC", "createdBy", creator))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listRoomsIsPublicAndCarriesRequestId() throws Exception {
        String creator = createUser(uniqueName("creator"));
        createRoom(creator, "PUBLIC");
        mockMvc.perform(get("/api/v1/rooms"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void getMissingRoomIs404() throws Exception {
        mockMvc.perform(get("/api/v1/rooms/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void joinPublicRoomAndListMembers() throws Exception {
        String creator = createUser(uniqueName("creator"));
        String joiner = createUser(uniqueName("joiner"));
        String roomId = createRoom(creator, "PUBLIC");
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/join")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", joiner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MEMBER"));
        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void joinPrivateRoomIs403() throws Exception {
        String creator = createUser(uniqueName("creator"));
        String joiner = createUser(uniqueName("joiner"));
        String roomId = createRoom(creator, "PRIVATE");
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/join")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", joiner))))
                .andExpect(status().isForbidden());
    }

    @Test
    void addDuplicateMemberIs409() throws Exception {
        String creator = createUser(uniqueName("creator"));
        String member = createUser(uniqueName("member"));
        String roomId = createRoom(creator, "PUBLIC");
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/members")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", member))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/members")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", member))))
                .andExpect(status().isConflict());
    }

    @Test
    void unreadCountFlowThroughRest() throws Exception {
        String creator = createUser(uniqueName("creator"));
        String reader = createUser(uniqueName("reader"));
        String roomId = createRoom(creator, "PUBLIC");
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/join")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", reader))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/messages")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "senderUsername", creator, "content", "hello"))))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/unread")
                        .param("username", reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));
        mockMvc.perform(post("/api/v1/rooms/" + roomId + "/read")
                        .header("X-API-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", reader))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));
    }

    @Test
    void deleteRoomByNonAdminIs403() throws Exception {
        String creator = createUser(uniqueName("creator"));
        String member = createUser(uniqueName("member"));
        String roomId = createRoom(creator, "PUBLIC");
        mockMvc.perform(delete("/api/v1/rooms/" + roomId)
                        .header("X-API-Key", KEY)
                        .param("requestedBy", member))
                .andExpect(status().isForbidden());
    }
}
