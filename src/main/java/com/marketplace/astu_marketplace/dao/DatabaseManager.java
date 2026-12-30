package com.marketplace.astu_marketplace.dao;

import com.marketplace.astu_marketplace.config.AppConfig;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;

/**
 * Manages PostgreSQL JDBC connections, schema initialization, and starter data seeding.
 */
public final class DatabaseManager {

    private static final List<String> DEFAULT_CATEGORIES = List.of(
            "Textbooks",
            "Electronics",
            "Clothes",
            "Stationery",
            "Furniture",
            "Other"
    );

    static {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("PostgreSQL JDBC driver not found on classpath.", e);
        }
    }

    private DatabaseManager() {}

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                AppConfig.dbUrl(),
                AppConfig.dbUsername(),
                AppConfig.dbPassword()
        );
    }

    public static void initializeDatabase() {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id BIGSERIAL PRIMARY KEY,
                        full_name VARCHAR(120) NOT NULL,
                        email VARCHAR(160) NOT NULL UNIQUE,
                        password VARCHAR(255) NOT NULL,
                        phone VARCHAR(40),
                        role VARCHAR(20) NOT NULL DEFAULT 'USER',
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS categories (
                        id BIGSERIAL PRIMARY KEY,
                        name VARCHAR(80) NOT NULL UNIQUE
                    )
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS products (
                        id BIGSERIAL PRIMARY KEY,
                        title VARCHAR(160) NOT NULL,
                        description VARCHAR(1000),
                        price NUMERIC(10, 2) NOT NULL,
                        image_path VARCHAR(255),
                        item_condition VARCHAR(40) DEFAULT 'Used',
                        location VARCHAR(120),
                        sold BOOLEAN NOT NULL DEFAULT FALSE,
                        seller_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        category_id BIGINT NOT NULL REFERENCES categories(id),
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            // Safe upgrade if tables already existed from earlier Hibernate schema
            stmt.execute("ALTER TABLE products ADD COLUMN IF NOT EXISTS item_condition VARCHAR(40) DEFAULT 'Used'");
            stmt.execute("ALTER TABLE products ADD COLUMN IF NOT EXISTS location VARCHAR(120)");

            // Replace legacy Hibernate chat tables (which had extra NOT NULL columns like product_title)
            boolean hasLegacyChat = false;
            try (Statement checkStmt = conn.createStatement();
                 ResultSet rs = checkStmt.executeQuery("""
                         SELECT 1 FROM information_schema.columns
                         WHERE table_schema = 'public' AND table_name = 'conversations' AND column_name = 'product_title'
                         """)) {
                hasLegacyChat = rs.next();
            }
            if (hasLegacyChat) {
                stmt.execute("DROP TABLE IF EXISTS chat_messages CASCADE");
                stmt.execute("DROP TABLE IF EXISTS conversations CASCADE");
                System.out.println("[DB] Upgraded legacy conversations/chat_messages tables to clean Servlet schema.");
            }

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS conversations (
                        id BIGSERIAL PRIMARY KEY,
                        product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
                        buyer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        seller_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        UNIQUE (product_id, buyer_id)
                    )
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS chat_messages (
                        id BIGSERIAL PRIMARY KEY,
                        conversation_id BIGINT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                        sender_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        body VARCHAR(2000) NOT NULL,
                        is_read BOOLEAN NOT NULL DEFAULT FALSE,
                        sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            // Safe upgrades if conversations / chat_messages already existed from an earlier schema
            stmt.execute("ALTER TABLE conversations ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
            stmt.execute("CREATE UNIQUE INDEX IF NOT EXISTS uq_conversations_product_buyer ON conversations (product_id, buyer_id)");
            stmt.execute("ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS body VARCHAR(2000) NOT NULL DEFAULT ''");
            stmt.execute("ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS is_read BOOLEAN NOT NULL DEFAULT FALSE");
            stmt.execute("ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");

            seedCategories(conn);
            removeDemoListings(conn);
            seedOptionalAdmin(conn);
            System.out.println("[DB] PostgreSQL schema initialized successfully at " + AppConfig.dbUrl());
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Failed to initialize PostgreSQL database (" + AppConfig.dbUrl() + "). "
                            + "Check that PostgreSQL is running and DB_PASSWORD is set. Cause: " + e.getMessage(), e);
        }
    }

    private static void seedCategories(Connection conn) throws SQLException {
        String sql = "INSERT INTO categories (name) VALUES (?) ON CONFLICT (name) DO NOTHING";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String category : DEFAULT_CATEGORIES) {
                ps.setString(1, category);
                ps.executeUpdate();
            }
        }
    }

    private static void removeDemoListings(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("""
                DELETE FROM products
                WHERE seller_id IN (
                    SELECT id FROM users WHERE email = 'demo.marketplace@astu.edu.et'
                )
                """)) {
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM users WHERE email = 'demo.marketplace@astu.edu.et'")) {
            ps.executeUpdate();
        }
    }

    private static void seedOptionalAdmin(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users WHERE UPPER(role) = 'ADMIN'")) {
            if (rs.next() && rs.getLong(1) > 0) {
                return;
            }
        }

        String adminPassword = AppConfig.adminPassword();
        if (adminPassword == null || adminPassword.isBlank()) {
            System.out.println("[Auth] No ADMIN account exists yet. Set ADMIN_PASSWORD env var before startup, "
                    + "or register a user and run: UPDATE users SET role = 'ADMIN' WHERE email = 'your@email';");
            return;
        }

        String email = AppConfig.adminEmail().trim().toLowerCase(Locale.ROOT);
        String hashed = new BCryptPasswordEncoder().encode(adminPassword);
        String sql = """
                INSERT INTO users (full_name, email, password, role, created_at)
                VALUES (?, ?, ?, 'ADMIN', CURRENT_TIMESTAMP)
                ON CONFLICT (email) DO NOTHING
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "Marketplace Admin");
            ps.setString(2, email);
            ps.setString(3, hashed);
            int inserted = ps.executeUpdate();
            if (inserted > 0) {
                System.out.println("[Auth] Created initial ADMIN account: " + email);
            }
        }
    }
}
