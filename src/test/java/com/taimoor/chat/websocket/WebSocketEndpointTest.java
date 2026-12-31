package com.taimoor.chat.websocket;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * The SockJS info endpoint proves the STOMP endpoint is registered and
 * reachable over plain HTTP (no raw socket needed for this check).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WebSocketEndpointTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sockJsInfoEndpointIsServed() throws Exception {
        mockMvc.perform(get("/ws/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.websocket").value(true));
    }
}
