package com.marketplace.astu_marketplace.config;

import com.marketplace.astu_marketplace.view.ErrorView;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Protects private routes using HttpSession tracking (Chapter 4).
 * - Logged-out users are redirected to /login with their target URL saved in the session.
 * - Non-admin users trying to open /admin/* receive HTTP 403 Access Denied.
 */
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) servletRequest;
        HttpServletResponse resp = (HttpServletResponse) servletResponse;

        if (!SessionUtil.isLoggedIn(req)) {
            HttpSession session = req.getSession(true);
            String target = buildReturnTarget(req);
            session.setAttribute(SessionUtil.ATTR_RETURN_TO, target);

            String ctx = req.getContextPath();
            String path = req.getRequestURI().substring(ctx.length());
            if (path.startsWith("/products/detail")) {
                SessionUtil.flashError(req, "Please sign in to view product details and contact the seller.");
            } else if (path.startsWith("/chat")) {
                SessionUtil.flashError(req, "Please sign in to chat with sellers and buyers.");
            } else if (path.startsWith("/seller")) {
                SessionUtil.flashError(req, "Please sign in to post or manage your listings.");
            } else if (path.startsWith("/admin")) {
                SessionUtil.flashError(req, "Please sign in with an Admin account.");
            }

            // If this is a polling JSON request, return 401 instead of HTML redirect
            if ("XMLHttpRequest".equalsIgnoreCase(req.getHeader("X-Requested-With"))) {
                resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                resp.setContentType("application/json;charset=UTF-8");
                resp.getWriter().write("{\"error\":\"unauthorized\"}");
                return;
            }

            resp.sendRedirect(ctx + "/login");
            return;
        }

        String ctx = req.getContextPath();
        String path = req.getRequestURI().substring(ctx.length());
        if (path.startsWith("/admin") && !SessionUtil.isAdmin(req)) {
            resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
            ErrorView.render(req, resp, 403, "Access Denied",
                    "Only Admin accounts can access the Admin Dashboard.");
            return;
        }

        chain.doFilter(servletRequest, servletResponse);
    }

    private String buildReturnTarget(HttpServletRequest req) {
        String ctx = req.getContextPath();
        String path = req.getRequestURI().substring(ctx.length());
        String query = req.getQueryString();
        String target = (query == null || query.isBlank()) ? path : path + "?" + query;
        if (!target.startsWith("/") || target.startsWith("//")) {
            return "/";
        }
        return target;
    }
}
