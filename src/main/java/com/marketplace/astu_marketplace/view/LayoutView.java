package com.marketplace.astu_marketplace.view;

import com.marketplace.astu_marketplace.config.SessionUtil;
import com.marketplace.astu_marketplace.dao.ChatDao;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import java.sql.SQLException;

/**
 * Shared page shell, topbar (Login button at top-right when logged out + borderless ⋮ menu), alerts, and footer.
 */
public final class LayoutView {

    private static final ChatDao CHAT_DAO = new ChatDao();

    private LayoutView() {}

    public static String pageStart(HttpServletRequest req, String title, String activePage) {
        String ctx = req.getContextPath();
        boolean loggedIn = SessionUtil.isLoggedIn(req);
        boolean isAdmin = SessionUtil.isAdmin(req);
        String userName = SessionUtil.getUserName(req);
        String csrf = SessionUtil.getOrCreateCsrfToken(req);
        boolean darkCookie = isDarkThemeCookie(req);

        int unread = 0;
        if (loggedIn) {
            try {
                unread = CHAT_DAO.countUnreadForUser(SessionUtil.getUserId(req));
            } catch (SQLException ignored) {}
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"en\"").append(darkCookie ? " data-theme=\"dark\"" : "").append("><head>")
                .append("<meta charset=\"UTF-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
                .append("<title>").append(Html.esc(title)).append(" | ASTU Marketplace</title>")
                .append("<script>(function(){try{var t=localStorage.getItem('astu-theme');")
                .append("if(t==='dark'){document.documentElement.setAttribute('data-theme','dark');}")
                .append("else if(t==='light'){document.documentElement.removeAttribute('data-theme');}}catch(e){}})();</script>")
                .append("<link rel=\"stylesheet\" href=\"").append(ctx).append("/css/style.css\">")
                .append("</head><body>");

        // Topbar
        sb.append("<header class=\"topbar\">")
                .append("<a class=\"brand\" href=\"").append(ctx).append("/\">")
                .append("<span class=\"brand-mark\" aria-hidden=\"true\">")
                .append("<svg width=\"18\" height=\"18\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2.2\" stroke-linecap=\"round\" stroke-linejoin=\"round\">")
                .append("<path d=\"M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z\"></path>")
                .append("<line x1=\"3\" y1=\"6\" x2=\"21\" y2=\"6\"></line>")
                .append("<path d=\"M16 10a4 4 0 0 1-8 0\"></path></svg></span>")
                .append("<span>ASTU Marketplace</span></a>");

        sb.append("<nav class=\"topbar-nav\" aria-label=\"Main navigation\">")
                .append("<a class=\"").append("home".equals(activePage) ? "active " : "").append("\" href=\"").append(ctx).append("/\">Home</a>")
                .append("<a class=\"").append("browse".equals(activePage) ? "active " : "").append("\" href=\"").append(ctx).append("/products\">Shop</a>")
                .append("<a href=\"").append(ctx).append("/about\">About</a>")
                .append("<a href=\"").append(ctx).append("/seller/new\">Sell</a>")
                .append("</nav>");

        sb.append("<div class=\"topbar-right\">");

        if (!loggedIn) {
            // Clear top-right Login button as requested
            sb.append("<a class=\"btn btn-primary btn-sm\" href=\"").append(ctx).append("/login\">Login</a>");
        } else {
            sb.append("<a class=\"nav-icon-btn\" href=\"").append(ctx).append("/chat\" title=\"Messages\">")
                    .append("<svg width=\"16\" height=\"16\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2.2\" stroke-linecap=\"round\" stroke-linejoin=\"round\">")
                    .append("<path d=\"M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z\"></path></svg>")
                    .append("<span>Chats</span>");
            if (unread > 0) {
                sb.append("<span class=\"unread-pill\">").append(unread).append("</span>");
            }
            sb.append("</a>");
            sb.append("<span class=\"user-pill\">").append(Html.esc(userName)).append("</span>");
        }

        // Borderless 3 vertical dots menu
        sb.append("<div class=\"menu-wrapper\" id=\"navMenu\">")
                .append("<button type=\"button\" class=\"menu-trigger\" id=\"menuToggle\" aria-label=\"Open navigation menu\" aria-haspopup=\"menu\" aria-expanded=\"false\">")
                .append("<svg width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"currentColor\" aria-hidden=\"true\">")
                .append("<circle cx=\"12\" cy=\"5\" r=\"2\"></circle>")
                .append("<circle cx=\"12\" cy=\"12\" r=\"2\"></circle>")
                .append("<circle cx=\"12\" cy=\"19\" r=\"2\"></circle></svg></button>")
                .append("<nav class=\"dropdown-menu\" id=\"dropdownMenu\" role=\"menu\">");

        sb.append(menuLink(ctx + "/", "Browse", "browse".equals(activePage), "",
                "<circle cx=\"11\" cy=\"11\" r=\"8\"></circle><line x1=\"21\" y1=\"21\" x2=\"16.65\" y2=\"16.65\"></line>", 0));

        if (loggedIn) {
            sb.append(menuLink(ctx + "/chat", "Messages", "chat".equals(activePage), "",
                    "<path d=\"M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z\"></path>", unread));
            sb.append(menuLink(ctx + "/seller", "My Listings", "listings".equals(activePage), "",
                    "<path d=\"M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z\"></path>", 0));
            sb.append(menuLink(ctx + "/seller/new", "Post Product", "post".equals(activePage), "is-primary",
                    "<line x1=\"12\" y1=\"5\" x2=\"12\" y2=\"19\"></line><line x1=\"5\" y1=\"12\" x2=\"19\" y2=\"12\"></line>", 0));
            if (isAdmin) {
                sb.append(menuLink(ctx + "/admin", "Admin Dashboard", "admin".equals(activePage), "",
                        "<path d=\"M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z\"></path>", 0));
            }
        }

        // Dark mode toggle
        sb.append("<button type=\"button\" class=\"dropdown-item\" id=\"themeToggle\" role=\"menuitem\">")
                .append("<svg class=\"icon-moon\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z\"></path></svg>")
                .append("<svg class=\"icon-sun\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><circle cx=\"12\" cy=\"12\" r=\"5\"></circle><line x1=\"12\" y1=\"1\" x2=\"12\" y2=\"3\"></line><line x1=\"12\" y1=\"21\" x2=\"12\" y2=\"23\"></line><line x1=\"4.22\" y1=\"4.22\" x2=\"5.64\" y2=\"5.64\"></line><line x1=\"18.36\" y1=\"18.36\" x2=\"19.78\" y2=\"19.78\"></line><line x1=\"1\" y1=\"12\" x2=\"3\" y2=\"12\"></line><line x1=\"21\" y1=\"12\" x2=\"23\" y2=\"12\"></line></svg>")
                .append("<span id=\"themeToggleLabel\">Dark Mode</span></button>");

        sb.append("<div class=\"dropdown-divider\"></div>");

        if (!loggedIn) {
            sb.append(menuLink(ctx + "/login", "Login", "login".equals(activePage), "",
                    "<path d=\"M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4\"></path><polyline points=\"10 17 15 12 10 7\"></polyline><line x1=\"15\" y1=\"12\" x2=\"3\" y2=\"12\"></line>", 0));
            sb.append(menuLink(ctx + "/register", "Register", "register".equals(activePage), "is-primary",
                    "<path d=\"M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2\"></path><circle cx=\"8.5\" cy=\"7\" r=\"4\"></circle><line x1=\"20\" y1=\"8\" x2=\"20\" y2=\"14\"></line><line x1=\"23\" y1=\"11\" x2=\"17\" y2=\"11\"></line>", 0));
        } else {
            sb.append("<form method=\"post\" action=\"").append(ctx).append("/logout\" style=\"margin:0;\">")
                    .append("<input type=\"hidden\" name=\"_csrf\" value=\"").append(Html.esc(csrf)).append("\">")
                    .append("<button type=\"submit\" class=\"dropdown-item is-danger\" role=\"menuitem\">")
                    .append("<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4\"></path><polyline points=\"16 17 21 12 16 7\"></polyline><line x1=\"21\" y1=\"12\" x2=\"9\" y2=\"12\"></line></svg>")
                    .append("<span>Logout</span></button></form>");
        }

        sb.append("</nav></div></div></header>");
        return sb.toString();
    }

    public static String flashAlerts(HttpServletRequest req) {
        String success = SessionUtil.consumeFlashSuccess(req);
        String error = SessionUtil.consumeFlashError(req);
        StringBuilder sb = new StringBuilder();
        if (success != null) {
            sb.append("<div class=\"alert alert-success\" role=\"status\"><span>")
                    .append(Html.esc(success))
                    .append("</span><button type=\"button\" class=\"alert-close\" onclick=\"this.parentElement.remove()\">&times;</button></div>");
        }
        if (error != null) {
            sb.append("<div class=\"alert alert-error\" role=\"alert\"><span>")
                    .append(Html.esc(error))
                    .append("</span><button type=\"button\" class=\"alert-close\" onclick=\"this.parentElement.remove()\">&times;</button></div>");
        }
        return sb.toString();
    }

    public static String pageEnd(HttpServletRequest req) {
        return "<footer class=\"page-footer\">ASTU University Student Marketplace &middot; Built with Java Servlets &amp; PostgreSQL</footer>"
                + "<script src=\"" + req.getContextPath() + "/js/app.js\"></script>"
                + "</body></html>";
    }

    public static String csrfInput(HttpServletRequest req) {
        return "<input type=\"hidden\" name=\"_csrf\" value=\"" + Html.esc(SessionUtil.getOrCreateCsrfToken(req)) + "\">";
    }

    private static boolean isDarkThemeCookie(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) {
            return false;
        }
        for (Cookie c : cookies) {
            if ("astu_theme".equals(c.getName())) {
                return "dark".equalsIgnoreCase(c.getValue());
            }
        }
        return false;
    }

    private static String menuLink(String href, String label, boolean active, String extraClass, String svgInner, int badge) {
        String cls = "dropdown-item" + (active ? " active" : "") + (extraClass.isEmpty() ? "" : " " + extraClass);
        StringBuilder sb = new StringBuilder();
        sb.append("<a class=\"").append(cls).append("\" role=\"menuitem\" href=\"").append(href).append("\">")
                .append("<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\">")
                .append(svgInner).append("</svg>")
                .append("<span>").append(Html.esc(label)).append("</span>");
        if (badge > 0) {
            sb.append("<span class=\"unread-pill\">").append(badge).append("</span>");
        }
        return sb.append("</a>").toString();
    }
}
