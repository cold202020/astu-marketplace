package com.marketplace.astu_marketplace.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Conversation {
    private Long id;
    private Long productId;
    private String productTitle;
    private BigDecimal productPrice;
    private String productImagePath;
    private boolean productSold;
    private Long buyerId;
    private String buyerName;
    private String buyerEmail;
    private Long sellerId;
    private String sellerName;
    private String sellerEmail;
    private String lastMessageBody;
    private LocalDateTime lastMessageAt;
    private int unreadCount;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductTitle() { return productTitle; }
    public void setProductTitle(String productTitle) { this.productTitle = productTitle; }

    public BigDecimal getProductPrice() { return productPrice; }
    public void setProductPrice(BigDecimal productPrice) { this.productPrice = productPrice; }

    public String getProductImagePath() { return productImagePath; }
    public void setProductImagePath(String productImagePath) { this.productImagePath = productImagePath; }

    public boolean isProductSold() { return productSold; }
    public void setProductSold(boolean productSold) { this.productSold = productSold; }

    public Long getBuyerId() { return buyerId; }
    public void setBuyerId(Long buyerId) { this.buyerId = buyerId; }

    public String getBuyerName() { return buyerName; }
    public void setBuyerName(String buyerName) { this.buyerName = buyerName; }

    public String getBuyerEmail() { return buyerEmail; }
    public void setBuyerEmail(String buyerEmail) { this.buyerEmail = buyerEmail; }

    public Long getSellerId() { return sellerId; }
    public void setSellerId(Long sellerId) { this.sellerId = sellerId; }

    public String getSellerName() { return sellerName; }
    public void setSellerName(String sellerName) { this.sellerName = sellerName; }

    public String getSellerEmail() { return sellerEmail; }
    public void setSellerEmail(String sellerEmail) { this.sellerEmail = sellerEmail; }

    public String getLastMessageBody() { return lastMessageBody; }
    public void setLastMessageBody(String lastMessageBody) { this.lastMessageBody = lastMessageBody; }

    public LocalDateTime getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(LocalDateTime lastMessageAt) { this.lastMessageAt = lastMessageAt; }

    public int getUnreadCount() { return unreadCount; }
    public void setUnreadCount(int unreadCount) { this.unreadCount = unreadCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public boolean involves(Long userId) {
        return userId != null && (userId.equals(buyerId) || userId.equals(sellerId));
    }

    public String otherPersonName(Long currentUserId) {
        return currentUserId != null && currentUserId.equals(buyerId) ? sellerName : buyerName;
    }

    public String otherPersonRole(Long currentUserId) {
        return currentUserId != null && currentUserId.equals(buyerId) ? "Seller" : "Buyer";
    }
}
