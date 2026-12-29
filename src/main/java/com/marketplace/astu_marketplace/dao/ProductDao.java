package com.marketplace.astu_marketplace.dao;

import com.marketplace.astu_marketplace.model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class ProductDao {

    private static final String BASE_SELECT = """
            SELECT p.id, p.title, p.description, p.price, p.image_path, p.item_condition, p.location,
                   p.sold, p.seller_id, u.full_name AS seller_name, u.email AS seller_email, u.phone AS seller_phone,
                   p.category_id, c.name AS category_name, p.created_at
            FROM products p
            JOIN users u ON u.id = p.seller_id
            JOIN categories c ON c.id = p.category_id
            """;

    public List<Product> search(String keyword, Long categoryId, String sortKey, boolean includeSold) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (!includeSold) {
            sql.append(" AND p.sold = FALSE ");
        }
        if (categoryId != null) {
            sql.append(" AND p.category_id = ? ");
            params.add(categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (LOWER(p.title) LIKE ? OR LOWER(COALESCE(p.description, '')) LIKE ?) ");
            String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            params.add(pattern);
            params.add(pattern);
        }

        String orderBy = switch (sortKey == null ? "newest" : sortKey) {
            case "price_asc" -> " ORDER BY p.price ASC, p.created_at DESC";
            case "price_desc" -> " ORDER BY p.price DESC, p.created_at DESC";
            default -> " ORDER BY p.created_at DESC";
        };
        sql.append(orderBy);

        List<Product> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public List<Product> findAll() throws SQLException {
        return search(null, null, "newest", true);
    }

    public List<Product> findBySeller(Long sellerId) throws SQLException {
        String sql = BASE_SELECT + " WHERE p.seller_id = ? ORDER BY p.created_at DESC";
        List<Product> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public List<Product> findRelated(Long categoryId, Long excludeProductId) throws SQLException {
        String sql = BASE_SELECT + """
                WHERE p.category_id = ? AND p.id <> ? AND p.sold = FALSE
                ORDER BY p.created_at DESC
                LIMIT 4
                """;
        List<Product> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, categoryId);
            ps.setLong(2, excludeProductId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public Optional<Product> findById(Long id) throws SQLException {
        String sql = BASE_SELECT + " WHERE p.id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<Product> findByIdAndSeller(Long id, Long sellerId) throws SQLException {
        String sql = BASE_SELECT + " WHERE p.id = ? AND p.seller_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Product create(Product product) throws SQLException {
        String sql = """
                INSERT INTO products
                    (title, description, price, image_path, item_condition, location, sold, seller_id, category_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                RETURNING id, created_at
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, product.getTitle());
            ps.setString(2, product.getDescription());
            ps.setBigDecimal(3, product.getPrice());
            ps.setString(4, product.getImagePath());
            ps.setString(5, product.getItemCondition() == null ? "Used" : product.getItemCondition());
            ps.setString(6, product.getLocation());
            ps.setBoolean(7, product.isSold());
            ps.setLong(8, product.getSellerId());
            ps.setLong(9, product.getCategoryId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    product.setId(rs.getLong("id"));
                    Timestamp ts = rs.getTimestamp("created_at");
                    if (ts != null) {
                        product.setCreatedAt(ts.toLocalDateTime());
                    }
                }
            }
            return product;
        }
    }

    public void update(Product product) throws SQLException {
        String sql = """
                UPDATE products
                SET title = ?, description = ?, price = ?, image_path = ?,
                    item_condition = ?, location = ?, category_id = ?
                WHERE id = ? AND seller_id = ?
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, product.getTitle());
            ps.setString(2, product.getDescription());
            ps.setBigDecimal(3, product.getPrice());
            ps.setString(4, product.getImagePath());
            ps.setString(5, product.getItemCondition() == null ? "Used" : product.getItemCondition());
            ps.setString(6, product.getLocation());
            ps.setLong(7, product.getCategoryId());
            ps.setLong(8, product.getId());
            ps.setLong(9, product.getSellerId());
            ps.executeUpdate();
        }
    }

    public boolean toggleSold(Long id, Long sellerIdOrNull) throws SQLException {
        String sql = sellerIdOrNull == null
                ? "UPDATE products SET sold = NOT sold WHERE id = ? RETURNING sold"
                : "UPDATE products SET sold = NOT sold WHERE id = ? AND seller_id = ? RETURNING sold";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            if (sellerIdOrNull != null) {
                ps.setLong(2, sellerIdOrNull);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Product not found or access denied.");
                }
                return rs.getBoolean("sold");
            }
        }
    }

    public void delete(Long id, Long sellerIdOrNull) throws SQLException {
        String sql = sellerIdOrNull == null
                ? "DELETE FROM products WHERE id = ?"
                : "DELETE FROM products WHERE id = ? AND seller_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            if (sellerIdOrNull != null) {
                ps.setLong(2, sellerIdOrNull);
            }
            ps.executeUpdate();
        }
    }

    public long countAll() throws SQLException {
        return countQuery("SELECT COUNT(*) FROM products");
    }

    public long countAvailable() throws SQLException {
        return countQuery("SELECT COUNT(*) FROM products WHERE sold = FALSE");
    }

    public long countSold() throws SQLException {
        return countQuery("SELECT COUNT(*) FROM products WHERE sold = TRUE");
    }

    public long countByCategory(Long categoryId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM products WHERE category_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    private long countQuery(String sql) throws SQLException {
        try (Connection conn = DatabaseManager.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    private Product map(ResultSet rs) throws SQLException {
        Product p = new Product();
        p.setId(rs.getLong("id"));
        p.setTitle(rs.getString("title"));
        p.setDescription(rs.getString("description"));
        p.setPrice(rs.getBigDecimal("price"));
        p.setImagePath(rs.getString("image_path"));
        p.setItemCondition(rs.getString("item_condition"));
        p.setLocation(rs.getString("location"));
        p.setSold(rs.getBoolean("sold"));
        p.setSellerId(rs.getLong("seller_id"));
        p.setSellerName(rs.getString("seller_name"));
        p.setSellerEmail(rs.getString("seller_email"));
        p.setSellerPhone(rs.getString("seller_phone"));
        p.setCategoryId(rs.getLong("category_id"));
        p.setCategoryName(rs.getString("category_name"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            p.setCreatedAt(ts.toLocalDateTime());
        }
        return p;
    }
}
