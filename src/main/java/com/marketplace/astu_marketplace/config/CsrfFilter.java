package com.marketplace.astu_marketplace.config;

import com.marketplace.astu_marketplace.view.ErrorView;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/**
 * Validates a session-bound CSRF token on state-changing POST requests.
 */
public class CsrfFilter implements Filter {

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) servletRequest;
        HttpServletResponse resp = (HttpServletResponse) servletResponse;

        if ("POST".equalsIgnoreCase(req.getMethod())) {
            String expected = SessionUtil.getOrCreateCsrfToken(req);
            String provided = req.getHeader("X-CSRF-Token");
            if (provided == null || provided.isBlank()) {
                String contentType = req.getContentType();
                if (contentType != null && contentType.toLowerCase().startsWith("multipart/form-data")) {
                    provided = extractQueryParam(req.getQueryString(), "_csrf");
                } else {
                    provided = req.getParameter("_csrf");
                }
            }
            if (provided == null || !constantTimeEquals(expected, provided)) {
                resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                ErrorView.render(req, resp, 403, "Invalid Security Token",
                        "Your form session expired. Please refresh the page and try again.");
                return;
            }
        }

        chain.doFilter(servletRequest, servletResponse);
    }

    private String extractQueryParam(String queryString, String name) {
        if (queryString == null || queryString.isBlank()) {
            return null;
        }
        for (String pair : queryString.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && name.equals(pair.substring(0, eq))) {
                return java.net.URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }
}
