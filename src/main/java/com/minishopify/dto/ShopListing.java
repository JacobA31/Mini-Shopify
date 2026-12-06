package com.minishopify.dto;

import com.minishopify.model.Shop;

import java.util.List;

/**
 * What the home page shows: the shops (A-Z) and the search or tag filter that picked them
 */
public record ShopListing(List<Shop> shops, String query, String activeTag) {
}
