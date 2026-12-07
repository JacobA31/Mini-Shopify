package com.minishopify.dto;

import java.util.List;

/**
 * What the home page shows: the shops (A-Z) and the search or tag filter that picked them
 */
public record ShopListing(List<ShopDetails> shops, String query, String activeTag) {
}
