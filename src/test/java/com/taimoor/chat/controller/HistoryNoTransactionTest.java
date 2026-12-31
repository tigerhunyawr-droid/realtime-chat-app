package com.taimoor.chat.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taimoor.chat.dto.RoomRequest;
import com.taimoor.chat.dto.UserRequest;
import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import com.taimoor.chat.service.MessageService;
import com.taimoor.chat.service.RoomService;
import com.taimoor.chat.service.UserService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Regression test for the LazyInitializationException the live smoke test
 * caught on 31 Dec 2026: history/search/members returned 500 when the
 * request ran without a surrounding transaction, because the responses were
 * mapped from detached entities outside the session.
 *
 * <p>Unlike the other controller tests, this class is deliberately NOT
 * {@code @Transactional}: each service call commits its own transaction,
 * exactly like production, so a lazy-loading bug fails here instead of in
 * front of a user. Unique names per test keep the shared test database
 * from colliding across tests.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class HistoryNoTransactionTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserService users;
    @Autowired
    private RoomService rooms;
    @Autowired
    private MessageService messages;

    private String username;
    private UUID roomId;
    private String marker;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        username = "notx-" + suffix;
        marker = "NoTxMarker" + suffix;
        users.createUser(new UserRequest(username, null, null));
        Room room = rooms.createRoom(new RoomRequest(
                "NoTx Room " + suffix, null, RoomType.PUBLIC, username));
        roomId = room.getId();
        messages.sendMessage(roomId, username, "first message about " + marker);
        messages.sendMessage(roomId, username, "second message about " + marker);
    }

    @Test
    void historyLoadsSenderOutsideTransaction() throws Exception {
        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].senderUsername").value(username))
                .andExpect(jsonPath("$.content[0].senderColour").exists());
    }

    @Test
    void searchLoadsSenderOutsideTransaction() throws Exception {
        mockMvc.perform(get("/api/v1/search").param("q", marker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].senderUsername").value(username));
    }

    @Test
    void membersLoadUserOutsideTransaction() throws Exception {
        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value(username))
                .andExpect(jsonPath("$[0].displayName").exists());
    }
}
