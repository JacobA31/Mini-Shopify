package com.minishopify.dto;

import java.math.BigDecimal;
import java.util.Objects;

/** Read-only view of one product in a past order, at the price the customer paid. */
public final class OrderLineView {

    private final Long productId;
    private final String productName;
    private final Long shopId;
    private final String shopName;
    private final int quantity;
    private final BigDecimal unitPrice;
    private final boolean hasImage;

    public OrderLineView(Long productId, String productName, Long shopId, String shopName,
                         int quantity, BigDecimal unitPrice, boolean hasImage) {
        this.productId = productId;
        this.productName = Objects.requireNonNull(productName, "productName");
        this.shopId = shopId;
        this.shopName = shopName;
        this.quantity = quantity;
        this.unitPrice = Objects.requireNonNull(unitPrice, "unitPrice");
        this.hasImage = hasImage;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public Long getShopId() {
        return shopId;
    }

    public String getShopName() {
        return shopName;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public boolean hasImage() {
        return hasImage;
    }
}