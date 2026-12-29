package com.marketplace.astu_marketplace.config;

import com.marketplace.astu_marketplace.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Central helper for HttpSession tracking (Chapter 4: JSESSIONID + session attributes).
 */
public final class SessionUtil {

    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_USER_NAME = "userName";
    public static final String ATTR_USER_EMAIL = "userEmail";
    public static final String ATTR_USER_ROLE = "userRole";
    public static final String ATTR_CSRF = "csrfToken";
    public static final String ATTR_RETURN_TO = "returnTo";
    public static final String ATTR_FLASH_SUCCESS = "flashSuccess";
    public static final String ATTR_FLASH_ERROR = "flashError";

    private static final SecureRandom RANDOM = new SecureRandom();

    private SessionUtil() {}

    public static void login(HttpServletRequest req, User user) {
        HttpSession old = req.getSession(false);
        String returnTo = null;
        if (old != null) {
            Object saved = old.getAttribute(ATTR_RETURN_TO);
            if (saved instanceof String s && s.startsWith("/") && !s.startsWith("//")) {
                returnTo = s;
            }
            old.invalidate();
        }
        HttpSession session = req.getSession(true);
        session.setMaxInactiveInterval(30 * 60);
        session.setAttribute(ATTR_USER_ID, user.getId());
        session.setAttribute(ATTR_USER_NAME, user.getFullName());
        session.setAttribute(ATTR_USER_EMAIL, user.getEmail());
        session.setAttribute(ATTR_USER_ROLE, user.getRole() == null ? "USER" : user.getRole().toUpperCase());
        session.setAttribute(ATTR_CSRF, generateToken());
        if (returnTo != null) {
            session.setAttribute(ATTR_RETURN_TO, returnTo);
        }
    }

    public static void logout(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    public static boolean isLoggedIn(HttpServletRequest req) {
        return getUserId(req) != null;
    }

    public static Long getUserId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object val = session.getAttribute(ATTR_USER_ID);
        return val instanceof Long id ? id : null;
    }

    public static String getUserName(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (String) session.getAttribute(ATTR_USER_NAME);
    }

    public static String getUserEmail(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (String) session.getAttribute(ATTR_USER_EMAIL);
    }

    public static String getUserRole(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (String) session.getAttribute(ATTR_USER_ROLE);
    }

    public static boolean isAdmin(HttpServletRequest req) {
        return "ADMIN".equalsIgnoreCase(getUserRole(req));
    }

    public static String getOrCreateCsrfToken(HttpServletRequest req) {
        HttpSession session = req.getSession(true);
        Object existing = session.getAttribute(ATTR_CSRF);
        if (existing instanceof String token && !token.isBlank()) {
            return token;
        }
        String token = generateToken();
        session.setAttribute(ATTR_CSRF, token);
        return token;
    }

    public static String consumeReturnTo(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object val = session.getAttribute(ATTR_RETURN_TO);
        session.removeAttribute(ATTR_RETURN_TO);
        if (val instanceof String s && s.startsWith("/") && !s.startsWith("//")) {
            return s;
        }
        return null;
    }

    public static void flashSuccess(HttpServletRequest req, String message) {
        req.getSession(true).setAttribute(ATTR_FLASH_SUCCESS, message);
    }

    public static void flashError(HttpServletRequest req, String message) {
        req.getSession(true).setAttribute(ATTR_FLASH_ERROR, message);
    }

    public static String consumeFlashSuccess(HttpServletRequest req) {
        return consumeFlash(req, ATTR_FLASH_SUCCESS);
    }

    public static String consumeFlashError(HttpServletRequest req) {
        return consumeFlash(req, ATTR_FLASH_ERROR);
    }

    private static String consumeFlash(HttpServletRequest req, String key) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object val = session.getAttribute(key);
        if (val != null) {
            session.removeAttribute(key);
            return val.toString();
        }
        return null;
    }

    private static String generateToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
