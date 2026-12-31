package com.taimoor.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.util.List;

@ConfigurationProperties(prefix = "chat")
public class ChatProperties {
    /**
     * Shared API key clients send in the X-API-Key header (and as the
     * {@code apiKey} STOMP connect header). Development default only —
     * override with APP_API_KEY in production.
     */
    private String apiKey = "chat-local-2026";

    /** Seconds after the last heartbeat before a user counts as offline. */
    private int presenceTimeoutSeconds = 30;

    /** Seconds a typing indicator stays visible without a refresh. */
    private int typingTimeoutSeconds = 5;

    /** REST message sends allowed per user per minute (token bucket). */
    private int rateLimitPerMinute = 30;

    /**
     * Origins allowed to open the /ws WebSocket handshake. Localhost only
     * by default — in production set CHAT_ALLOWED_ORIGINS (comma-separated)
     * to the deployed frontend origin, e.g.
     * https://realtime-chat-app.vercel.app.
     */
    private List<String> allowedOrigins = List.of(
            "http://localhost:5173", "http://localhost:3000", "http://localhost:8080");

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public int getPresenceTimeoutSeconds() { return presenceTimeoutSeconds; }
    public void setPresenceTimeoutSeconds(int presenceTimeoutSeconds) { this.presenceTimeoutSeconds = presenceTimeoutSeconds; }
    public int getTypingTimeoutSeconds() { return typingTimeoutSeconds; }
    public void setTypingTimeoutSeconds(int typingTimeoutSeconds) { this.typingTimeoutSeconds = typingTimeoutSeconds; }
    public int getRateLimitPerMinute() { return rateLimitPerMinute; }
    public void setRateLimitPerMinute(int rateLimitPerMinute) { this.rateLimitPerMinute = rateLimitPerMinute; }
    public List<String> getAllowedOrigins() { return allowedOrigins; }
    public void setAllowedOrigins(List<String> allowedOrigins) { this.allowedOrigins = allowedOrigins; }
}
