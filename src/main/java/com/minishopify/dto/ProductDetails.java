package com.minishopify.dto;

import java.math.BigDecimal;
import java.util.Objects;

/** Read-only view of one product on its details page, with corresponding shop it belongs to. */
public final class ProductDetails {

    private final Long id;
    private final String name;
    private final String description;
    private final BigDecimal price;
    private final int inventory;
    private final boolean hasImage;
    private final Long shopId;
    private final String shopName;

    public ProductDetails(Long id, String name, String description, BigDecimal price, int inventory,
                          boolean hasImage, Long shopId, String shopName) {
        this.id = id;
        this.name = Objects.requireNonNull(name, "name");
        this.description = description;
        this.price = Objects.requireNonNull(price, "price");
        this.inventory = inventory;
        this.hasImage = hasImage;
        this.shopId = shopId;
        this.shopName = shopName;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getInventory() {
        return inventory;
    }

    public boolean hasImage() {
        return hasImage;
    }

    public Long getShopId() {
        return shopId;
    }

    public String getShopName() {
        return shopName;
    }

    public boolean isInStock() {
        return inventory > 0;
    }
}
