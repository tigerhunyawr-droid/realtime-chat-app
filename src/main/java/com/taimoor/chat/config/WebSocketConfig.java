package com.taimoor.chat.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * STOMP over WebSocket, served at {@code /ws} with SockJS fallback.
 *
 * <p>Clients send to {@code /app/...} and subscribe to {@code /topic/...}:
 * <ul>
 *   <li>{@code /app/rooms/{roomId}/send} — send a message, broadcast to
 *       {@code /topic/rooms/{roomId}}</li>
 *   <li>{@code /app/rooms/{roomId}/typing} — typing indicator, broadcast to
 *       {@code /topic/rooms/{roomId}/typing}</li>
 *   <li>{@code /app/rooms/{roomId}/presence} — heartbeat, presence list
 *       broadcast to {@code /topic/rooms/{roomId}/presence}</li>
 * </ul>
 * Native WebSocket clients can also connect directly to
 * {@code ws://host/ws/websocket} (the SockJS native transport).
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor authInterceptor;

    public WebSocketConfig(WebSocketAuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.setMessageSizeLimit(64 * 1024);
        registration.setSendBufferSizeLimit(512 * 1024);
        registration.setSendTimeLimit(20_000);
    }
}
