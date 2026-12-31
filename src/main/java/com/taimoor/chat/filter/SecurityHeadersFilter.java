package com.taimoor.chat.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Security response headers, applied to every response (including 401s
 * from the API-key filter, because this filter runs first).
 *
 * <ul>
 *   <li>X-Content-Type-Options: nosniff — stop MIME sniffing.</li>
 *   <li>X-Frame-Options: DENY — the app must never load inside a frame
 *       (clickjacking).</li>
 *   <li>Referrer-Policy: no-referrer — never leak URLs to other sites.</li>
 *   <li>Content-Security-Policy on /api/* only: the JSON API serves no
 *       HTML, so it can refuse everything. Swagger UI and the SockJS
 *       iframe transport are deliberately left without a CSP, because
 *       they need inline scripts and an iframe to work.</li>
 * </ul>
 */
public class SecurityHeadersFilter implements Filter {

    static final String API_CSP = "default-src 'none'; frame-ancestors 'none'";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        httpResponse.setHeader("X-Content-Type-Options", "nosniff");
        httpResponse.setHeader("X-Frame-Options", "DENY");
        httpResponse.setHeader("Referrer-Policy", "no-referrer");
        if (request instanceof HttpServletRequest httpRequest
                && httpRequest.getRequestURI().startsWith("/api/")) {
            httpResponse.setHeader("Content-Security-Policy", API_CSP);
        }
        chain.doFilter(request, response);
    }
}
