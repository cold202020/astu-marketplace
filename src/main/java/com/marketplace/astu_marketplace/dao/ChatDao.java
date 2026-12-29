package com.marketplace.astu_marketplace.dao;

import com.marketplace.astu_marketplace.model.ChatMessage;
import com.marketplace.astu_marketplace.model.Conversation;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ChatDao {

    public Long findOrCreateConversation(Long productId, Long buyerId, Long sellerId) throws SQLException {
        String select = "SELECT id FROM conversations WHERE product_id = ? AND buyer_id = ?";
        try (Connection conn = DatabaseManager.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(select)) {
                ps.setLong(1, productId);
                ps.setLong(2, buyerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getLong("id");
                    }
                }
            }
            String insert = """
                    INSERT INTO conversations (product_id, buyer_id, seller_id, created_at)
                    VALUES (?, ?, ?, CURRENT_TIMESTAMP)
                    RETURNING id
                    """;
            try (PreparedStatement ips = conn.prepareStatement(insert)) {
                ips.setLong(1, productId);
                ips.setLong(2, buyerId);
                ips.setLong(3, sellerId);
                try (ResultSet rs = ips.executeQuery()) {
                    if (rs.next()) {
                        return rs.getLong("id");
                    }
                }
            } catch (SQLException e) {
                if ("23505".equals(e.getSQLState())) {
                    try (PreparedStatement ps = conn.prepareStatement(select)) {
                        ps.setLong(1, productId);
                        ps.setLong(2, buyerId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                return rs.getLong("id");
                            }
                        }
                    }
                }
                throw e;
            }
        }
        throw new SQLException("Could not create conversation.");
    }

    public List<Conversation> findUserConversations(Long userId) throws SQLException {
        String sql = """
                SELECT c.id, c.product_id, p.title AS product_title, p.price AS product_price,
                       p.image_path AS product_image_path, p.sold AS product_sold,
                       c.buyer_id, b.full_name AS buyer_name, b.email AS buyer_email,
                       c.seller_id, s.full_name AS seller_name, s.email AS seller_email,
                       c.created_at,
                       (SELECT m.body FROM chat_messages m WHERE m.conversation_id = c.id ORDER BY m.sent_at DESC, m.id DESC LIMIT 1) AS last_body,
                       (SELECT m.sent_at FROM chat_messages m WHERE m.conversation_id = c.id ORDER BY m.sent_at DESC, m.id DESC LIMIT 1) AS last_at,
                       (SELECT COUNT(*) FROM chat_messages m WHERE m.conversation_id = c.id AND m.sender_id <> ? AND m.is_read = FALSE) AS unread_count
                FROM conversations c
                JOIN products p ON p.id = c.product_id
                JOIN users b ON b.id = c.buyer_id
                JOIN users s ON s.id = c.seller_id
                WHERE c.buyer_id = ? OR c.seller_id = ?
                ORDER BY COALESCE(
                    (SELECT MAX(m.sent_at) FROM chat_messages m WHERE m.conversation_id = c.id),
                    c.created_at
                ) DESC
                """;
        List<Conversation> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, userId);
            ps.setLong(3, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapConversation(rs));
                }
            }
        }
        return list;
    }

    public Optional<Conversation> findConversationById(Long conversationId, Long currentUserId) throws SQLException {
        String sql = """
                SELECT c.id, c.product_id, p.title AS product_title, p.price AS product_price,
                       p.image_path AS product_image_path, p.sold AS product_sold,
                       c.buyer_id, b.full_name AS buyer_name, b.email AS buyer_email,
                       c.seller_id, s.full_name AS seller_name, s.email AS seller_email,
                       c.created_at,
                       (SELECT m.body FROM chat_messages m WHERE m.conversation_id = c.id ORDER BY m.sent_at DESC, m.id DESC LIMIT 1) AS last_body,
                       (SELECT m.sent_at FROM chat_messages m WHERE m.conversation_id = c.id ORDER BY m.sent_at DESC, m.id DESC LIMIT 1) AS last_at,
                       (SELECT COUNT(*) FROM chat_messages m WHERE m.conversation_id = c.id AND m.sender_id <> ? AND m.is_read = FALSE) AS unread_count
                FROM conversations c
                JOIN products p ON p.id = c.product_id
                JOIN users b ON b.id = c.buyer_id
                JOIN users s ON s.id = c.seller_id
                WHERE c.id = ?
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, currentUserId);
            ps.setLong(2, conversationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapConversation(rs)) : Optional.empty();
            }
        }
    }

    public List<ChatMessage> findMessages(Long conversationId) throws SQLException {
        String sql = """
                SELECT m.id, m.conversation_id, m.sender_id, u.full_name AS sender_name,
                       m.body, m.is_read, m.sent_at
                FROM chat_messages m
                JOIN users u ON u.id = m.sender_id
                WHERE m.conversation_id = ?
                ORDER BY m.sent_at ASC, m.id ASC
                """;
        List<ChatMessage> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapMessage(rs));
                }
            }
        }
        return list;
    }

    public ChatMessage addMessage(Long conversationId, Long senderId, String body) throws SQLException {
        String sql = """
                INSERT INTO chat_messages (conversation_id, sender_id, body, is_read, sent_at)
                VALUES (?, ?, ?, FALSE, CURRENT_TIMESTAMP)
                RETURNING id, sent_at
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            ps.setLong(2, senderId);
            ps.setString(3, body);
            try (ResultSet rs = ps.executeQuery()) {
                ChatMessage msg = new ChatMessage();
                msg.setConversationId(conversationId);
                msg.setSenderId(senderId);
                msg.setBody(body);
                msg.setRead(false);
                if (rs.next()) {
                    msg.setId(rs.getLong("id"));
                    Timestamp ts = rs.getTimestamp("sent_at");
                    if (ts != null) {
                        msg.setSentAt(ts.toLocalDateTime());
                    }
                }
                return msg;
            }
        }
    }

    public void markConversationRead(Long conversationId, Long readerId) throws SQLException {
        String sql = "UPDATE chat_messages SET is_read = TRUE WHERE conversation_id = ? AND sender_id <> ? AND is_read = FALSE";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            ps.setLong(2, readerId);
            ps.executeUpdate();
        }
    }

    public int countUnreadForUser(Long userId) throws SQLException {
        String sql = """
                SELECT COUNT(*)
                FROM chat_messages m
                JOIN conversations c ON c.id = m.conversation_id
                WHERE (c.buyer_id = ? OR c.seller_id = ?)
                  AND m.sender_id <> ?
                  AND m.is_read = FALSE
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, userId);
            ps.setLong(3, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public long countConversations() throws SQLException {
        try (Connection conn = DatabaseManager.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM conversations")) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    public long countMessages() throws SQLException {
        try (Connection conn = DatabaseManager.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM chat_messages")) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    private Conversation mapConversation(ResultSet rs) throws SQLException {
        Conversation c = new Conversation();
        c.setId(rs.getLong("id"));
        c.setProductId(rs.getLong("product_id"));
        c.setProductTitle(rs.getString("product_title"));
        c.setProductPrice(rs.getBigDecimal("product_price"));
        c.setProductImagePath(rs.getString("product_image_path"));
        c.setProductSold(rs.getBoolean("product_sold"));
        c.setBuyerId(rs.getLong("buyer_id"));
        c.setBuyerName(rs.getString("buyer_name"));
        c.setBuyerEmail(rs.getString("buyer_email"));
        c.setSellerId(rs.getLong("seller_id"));
        c.setSellerName(rs.getString("seller_name"));
        c.setSellerEmail(rs.getString("seller_email"));
        c.setLastMessageBody(rs.getString("last_body"));
        c.setUnreadCount(rs.getInt("unread_count"));
        Timestamp lastAt = rs.getTimestamp("last_at");
        if (lastAt != null) {
            c.setLastMessageAt(lastAt.toLocalDateTime());
        }
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            c.setCreatedAt(createdAt.toLocalDateTime());
        }
        return c;
    }

    private ChatMessage mapMessage(ResultSet rs) throws SQLException {
        ChatMessage m = new ChatMessage();
        m.setId(rs.getLong("id"));
        m.setConversationId(rs.getLong("conversation_id"));
        m.setSenderId(rs.getLong("sender_id"));
        m.setSenderName(rs.getString("sender_name"));
        m.setBody(rs.getString("body"));
        m.setRead(rs.getBoolean("is_read"));
        Timestamp ts = rs.getTimestamp("sent_at");
        if (ts != null) {
            m.setSentAt(ts.toLocalDateTime());
        }
        return m;
    }
}
