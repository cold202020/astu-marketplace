package com.marketplace.astu_marketplace.servlet;

import com.marketplace.astu_marketplace.config.SessionUtil;
import com.marketplace.astu_marketplace.dao.ChatDao;
import com.marketplace.astu_marketplace.dao.ProductDao;
import com.marketplace.astu_marketplace.model.ChatMessage;
import com.marketplace.astu_marketplace.model.Conversation;
import com.marketplace.astu_marketplace.model.Product;
import com.marketplace.astu_marketplace.view.ErrorView;
import com.marketplace.astu_marketplace.view.Html;
import com.marketplace.astu_marketplace.view.LayoutView;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Facebook Messenger-style private buyer <-> seller chat room.
 * - GET  /chat?id=<convId>       -> Inbox + active conversation
 * - GET  /chat/messages?id=<id>  -> JSON message list for live polling
 * - POST /chat/start             -> Creates/finds conversation from a product page & sends first message
 * - POST /chat/send              -> Sends reply inside an existing conversation
 */
public class ChatServlet extends HttpServlet {

    private ChatDao chatDao;
    private ProductDao productDao;

    @Override
    public void init() {
        this.chatDao = new ChatDao();
        this.productDao = new ProductDao();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        try {
            if ("/messages".equals(pathInfo)) {
                handleMessagesJson(req, resp);
            } else {
                renderChatRoom(req, resp);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            ErrorView.render(req, resp, 500, "Database Error", e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        try {
            if ("/start".equals(pathInfo)) {
                handleStart(req, resp);
            } else if ("/send".equals(pathInfo)) {
                handleSend(req, resp);
            } else {
                ErrorView.render(req, resp, 404, "Not Found", "Unknown chat action.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            ErrorView.render(req, resp, 500, "Database Error", e.getMessage());
        }
    }

    private void handleStart(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        Long currentUserId = SessionUtil.getUserId(req);
        Long productId = parseLong(req.getParameter("productId"));
        String body = trim(req.getParameter("message"));
        if (body.isBlank()) {
            body = "Is this still available?";
        }
        if (body.length() > 2000) {
            body = body.substring(0, 2000);
        }

        Optional<Product> opt = (productId == null) ? Optional.empty() : productDao.findById(productId);
        if (opt.isEmpty()) {
            SessionUtil.flashError(req, "Product not found.");
            resp.sendRedirect(req.getContextPath() + "/");
            return;
        }
        Product product = opt.get();
        if (currentUserId.equals(product.getSellerId())) {
            SessionUtil.flashError(req, "You cannot start a chat with yourself on your own listing.");
            resp.sendRedirect(req.getContextPath() + "/products/detail?id=" + productId);
            return;
        }

        Long convId = chatDao.findOrCreateConversation(product.getId(), currentUserId, product.getSellerId());
        chatDao.addMessage(convId, currentUserId, body);
        resp.sendRedirect(req.getContextPath() + "/chat?id=" + convId);
    }

    private void handleSend(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        Long currentUserId = SessionUtil.getUserId(req);
        Long convId = parseLong(req.getParameter("conversationId"));
        String body = trim(req.getParameter("message"));

        if (convId == null) {
            resp.sendRedirect(req.getContextPath() + "/chat");
            return;
        }
        Optional<Conversation> opt = chatDao.findConversationById(convId, currentUserId);
        if (opt.isEmpty() || !opt.get().involves(currentUserId)) {
            ErrorView.render(req, resp, 403, "Access Denied", "You are not part of this conversation.");
            return;
        }
        if (!body.isBlank()) {
            if (body.length() > 2000) {
                body = body.substring(0, 2000);
            }
            chatDao.addMessage(convId, currentUserId, body);
        }
        resp.sendRedirect(req.getContextPath() + "/chat?id=" + convId);
    }

    private void handleMessagesJson(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        Long currentUserId = SessionUtil.getUserId(req);
        Long convId = parseLong(req.getParameter("id"));
        if (convId == null) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write("[]");
            return;
        }
        Optional<Conversation> opt = chatDao.findConversationById(convId, currentUserId);
        if (opt.isEmpty() || !opt.get().involves(currentUserId)) {
            resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write("[]");
            return;
        }

        chatDao.markConversationRead(convId, currentUserId);
        List<ChatMessage> messages = chatDao.findMessages(convId);

        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            if (i > 0) json.append(',');
            json.append('{')
                    .append("\"id\":").append(m.getId()).append(',')
                    .append("\"senderId\":").append(m.getSenderId()).append(',')
                    .append("\"senderName\":").append(Html.jsonStr(m.getSenderName())).append(',')
                    .append("\"body\":").append(Html.jsonStr(m.getBody())).append(',')
                    .append("\"sentAt\":").append(Html.jsonStr(Html.dateTime(m.getSentAt())))
                    .append('}');
        }
        json.append(']');

        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write(json.toString());
    }

    private void renderChatRoom(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        Long currentUserId = SessionUtil.getUserId(req);
        List<Conversation> conversations = chatDao.findUserConversations(currentUserId);
        Long selectedId = parseLong(req.getParameter("id"));
        Conversation active = null;

        if (selectedId != null) {
            Optional<Conversation> opt = chatDao.findConversationById(selectedId, currentUserId);
            if (opt.isPresent()) {
                if (!opt.get().involves(currentUserId)) {
                    ErrorView.render(req, resp, 403, "Access Denied", "You cannot view someone else's private chat.");
                    return;
                }
                active = opt.get();
            }
        } else if (!conversations.isEmpty()) {
            active = conversations.get(0);
        }

        List<ChatMessage> messages = List.of();
        if (active != null) {
            chatDao.markConversationRead(active.getId(), currentUserId);
            messages = chatDao.findMessages(active.getId());
            // Refresh unread count inside sidebar list
            conversations = chatDao.findUserConversations(currentUserId);
        }

        String ctx = req.getContextPath();
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, "Messages", "chat"));
        out.println("<main class=\"container\">");
        out.println(LayoutView.flashAlerts(req));

        if (conversations.isEmpty()) {
            out.println("<section class=\"empty-state\"><h2>No messages yet</h2>"
                    + "<p>Open any product and click <strong>Send</strong> next to &ldquo;Is this still available?&rdquo; to start a private chat with the seller.</p>"
                    + "<a class=\"btn btn-primary\" href=\"" + ctx + "/\">Browse Products</a></section>");
        } else {
            out.println("<div class=\"chat-shell\">");

            // Left inbox sidebar
            out.println("<aside class=\"chat-sidebar\"><div class=\"chat-sidebar-head\"><h2>Chats</h2>"
                    + "<span style=\"font-size:0.82rem;color:var(--muted);font-weight:600;\">" + conversations.size() + "</span></div>");
            out.println("<div class=\"conv-list\">");
            for (Conversation c : conversations) {
                boolean isActive = active != null && active.getId().equals(c.getId());
                out.println("<a class=\"conv-item" + (isActive ? " active" : "") + "\" href=\"" + ctx + "/chat?id=" + c.getId() + "\">");
                if (c.getProductImagePath() != null && !c.getProductImagePath().isBlank()) {
                    out.println("<img class=\"conv-thumb\" src=\"" + ctx + Html.esc(c.getProductImagePath()) + "\" alt=\"\">");
                } else {
                    out.println("<div class=\"conv-thumb\">" + Html.initial(c.otherPersonName(currentUserId)) + "</div>");
                }
                out.println("<div class=\"conv-meta\">");
                out.println("<div class=\"conv-name-row\"><span class=\"conv-name\">" + Html.esc(c.otherPersonName(currentUserId)) + "</span>");
                if (c.getUnreadCount() > 0) {
                    out.println("<span class=\"unread-pill\">" + c.getUnreadCount() + "</span>");
                }
                out.println("</div>");
                out.println("<div class=\"conv-product\">" + Html.esc(c.getProductTitle()) + "</div>");
                out.println("<div class=\"conv-last\">" + Html.esc(c.getLastMessageBody() != null ? c.getLastMessageBody() : "No messages yet") + "</div>");
                out.println("</div></a>");
            }
            out.println("</div></aside>");

            // Right active conversation pane
            out.println("<section class=\"chat-main\">");
            if (active != null) {
                out.println("<div class=\"chat-header\"><div class=\"chat-header-info\">");
                out.println("<span class=\"avatar-circle\">" + Html.initial(active.otherPersonName(currentUserId)) + "</span>");
                out.println("<div><h3>" + Html.esc(active.otherPersonName(currentUserId))
                        + " <span style=\"font-size:0.78rem;color:var(--muted);font-weight:600;\">(" + active.otherPersonRole(currentUserId) + ")</span></h3>");
                out.println("<div class=\"chat-header-sub\">" + Html.esc(active.getProductTitle())
                        + " &middot; " + Html.price(active.getProductPrice()) + " ETB"
                        + (active.isProductSold() ? " &middot; <strong>Sold</strong>" : "") + "</div></div></div>");
                out.println("<a class=\"btn btn-secondary btn-sm\" href=\"" + ctx + "/products/detail?id=" + active.getProductId() + "\">View Product</a></div>");

                out.println("<div class=\"chat-messages\" id=\"chatMessages\" data-conversation-id=\"" + active.getId()
                        + "\" data-user-id=\"" + currentUserId + "\" data-ctx=\"" + ctx + "\">");
                for (ChatMessage m : messages) {
                    boolean mine = currentUserId.equals(m.getSenderId());
                    out.println("<div class=\"msg-row " + (mine ? "mine" : "theirs") + "\">");
                    out.println("<div class=\"msg-bubble\">" + Html.esc(m.getBody()) + "</div>");
                    out.println("<div class=\"msg-time\">" + (mine ? "You" : Html.esc(m.getSenderName())) + " &middot; " + Html.dateTime(m.getSentAt()) + "</div>");
                    out.println("</div>");
                }
                out.println("</div>");

                out.println("<div class=\"chat-composer\">");
                out.println("<div class=\"quick-chips\">"
                        + "<button type=\"button\" class=\"quick-chip\" data-target-input=\"chatInput\" data-quick-msg=\"Is this still available?\">Is this still available?</button>"
                        + "<button type=\"button\" class=\"quick-chip\" data-target-input=\"chatInput\" data-quick-msg=\"Yes, it is still available!\">Yes, still available!</button>"
                        + "<button type=\"button\" class=\"quick-chip\" data-target-input=\"chatInput\" data-quick-msg=\"Let's meet at the Main Gate.\">Meet at Main Gate</button>"
                        + "<button type=\"button\" class=\"quick-chip\" data-target-input=\"chatInput\" data-quick-msg=\"Sorry, it's already sold.\">Already sold</button>"
                        + "</div>");
                out.println("<form class=\"chat-input-row\" method=\"post\" action=\"" + ctx + "/chat/send\">");
                out.println(LayoutView.csrfInput(req));
                out.println("<input type=\"hidden\" name=\"conversationId\" value=\"" + active.getId() + "\">");
                out.println("<input id=\"chatInput\" type=\"text\" name=\"message\" maxlength=\"2000\" placeholder=\"Write a message...\" required autocomplete=\"off\">");
                out.println("<button type=\"submit\" class=\"btn btn-primary btn-sm\">Send</button></form></div>");
            }
            out.println("</section></div>");
        }

        out.println("</main>");
        out.println(LayoutView.pageEnd(req));
    }

    private Long parseLong(String v) {
        if (v == null || v.isBlank()) return null;
        try { return Long.parseLong(v.trim()); } catch (NumberFormatException e) { return null; }
    }

    private String trim(String v) {
        return v == null ? "" : v.trim();
    }
}
