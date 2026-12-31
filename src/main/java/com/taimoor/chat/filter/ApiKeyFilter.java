package com.taimoor.chat.filter;

import com.taimoor.chat.config.ChatProperties;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * API-key filter. Public reads (room list, message history, search, user
 * profiles, presence reads) are open to everyone; every write and every
 * admin endpoint needs a valid X-API-Key header, compared in constant time
 * so a timing attack cannot leak the key. A missing or wrong key gets a
 * 401 in RFC 7807 shape.
 */
public class ApiKeyFilter implements Filter {
    private final String expectedKey;

    public ApiKeyFilter(ChatProperties properties) {
        this.expectedKey = properties.getApiKey();
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String path = httpRequest.getRequestURI();
        if (!path.startsWith("/api/")) {
            chain.doFilter(request, response);
            return;
        }
        if (isPublicRead(httpRequest.getMethod(), path)) {
            chain.doFilter(request, response);
            return;
        }
        String supplied = httpRequest.getHeader("X-API-Key");
        if (supplied == null || !constantTimeEquals(supplied, expectedKey)) {
            httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            httpResponse.setContentType("application/problem+json");
            httpResponse.getWriter().write(
                    "{\"type\":\"about:blank\",\"title\":\"Unauthorized\",\"status\":401,"
                    + "\"detail\":\"A valid X-API-Key header is required.\",\"instance\":\"" + path + "\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    /** True only for the public GET endpoints listed below. */
    static boolean isPublicRead(String method, String path) {
        if (!"GET".equalsIgnoreCase(method)) {
            return false;
        }
        if (path.equals("/api/v1/rooms") || path.equals("/api/v1/search")
                || path.equals("/api/v1/users") || path.equals("/api/v1/presence/online")) {
            return true;
        }
        if (path.startsWith("/api/v1/users/")) {
            String rest = path.substring("/api/v1/users/".length());
            return !rest.isEmpty() && !rest.contains("/");
        }
        if (path.startsWith("/api/v1/rooms/")) {
            String rest = path.substring("/api/v1/rooms/".length());
            // /api/v1/rooms/{id}, /{id}/messages, /{id}/members, /{id}/presence, /{id}/unread
            if (rest.isEmpty() || rest.contains("/") && rest.split("/").length > 2) {
                return false;
            }
            if (rest.contains("/")) {
                String tail = rest.substring(rest.indexOf('/') + 1);
                return tail.equals("messages") || tail.equals("members")
                        || tail.equals("presence") || tail.equals("unread");
            }
            return true;
        }
        return false;
    }

    private static boolean constantTimeEquals(String a, String b) {
        byte[] x = a.getBytes(StandardCharsets.UTF_8);
        byte[] y = b.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(x, y);
    }
}
