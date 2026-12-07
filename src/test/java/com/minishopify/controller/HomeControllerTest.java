package com.minishopify.controller;

import com.minishopify.config.SecurityConfig;
import org.springframework.context.annotation.Import;
import com.minishopify.dto.ShopDetails;
import com.minishopify.dto.ShopListing;
import com.minishopify.service.ShopService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Example web-layer test: {@code @WebMvcTest} starts only the MVC layer for one controller,
 * so it is fast. Services the controller needs are replaced with {@code @MockitoBean}.
 */
@Import(SecurityConfig.class)
@WebMvcTest(HomeController.class)
class HomeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ShopService shopService;

    @BeforeEach
    void noShopsByDefault() {
        when(shopService.findShops(any(), any())).thenReturn(new ShopListing(List.of(), null, null));
    }

    @Test
    void homePageRendersIndexView() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"));
    }

    @Test
    void searchRendersMatchingShopsWithTags() throws Exception {
        ShopDetails shop = new ShopDetails(1L, "Coffee Shop", "Fresh coffee", List.of("espresso"));
        when(shopService.hasShops()).thenReturn(true);
        when(shopService.findShops("coffee", null)).thenReturn(new ShopListing(List.of(shop), "coffee", null));

        mockMvc.perform(get("/").param("query", "coffee"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Coffee Shop")))
                .andExpect(content().string(containsString("Fresh coffee")))
                .andExpect(content().string(containsString("espresso")))
                .andExpect(content().string(containsString("Clear search")));
    }

    @Test
    void searchWithNoMatchesShowsEmptyState() throws Exception {
        when(shopService.hasShops()).thenReturn(true);

        mockMvc.perform(get("/").param("query", "nothing"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No shops found.")))
                .andExpect(content().string(not(containsString("Create a shop to get started."))));
    }

    @Test
    void homePageListsEveryShopAndTheTagFilter() throws Exception {
        when(shopService.hasShops()).thenReturn(true);
        when(shopService.findShops(null, null)).thenReturn(
                new ShopListing(List.of(new ShopDetails(1L, "Book shop", null, List.of()), new ShopDetails(2L, "Coffee shop", null, List.of())), null, null));
        when(shopService.listTagNames()).thenReturn(List.of("coffee"));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Book shop")))
                .andExpect(content().string(containsString("Coffee shop")))
                .andExpect(content().string(containsString("href=\"/?tag=coffee\"")))
                .andExpect(content().string(not(containsString("No shops found."))));
    }

    @Test
    void tagFilterShowsTheTagAndAClearLink() throws Exception {
        ShopDetails shop = new ShopDetails(1L, "Corner Store", null, List.of("coffee"));
        when(shopService.hasShops()).thenReturn(true);
        when(shopService.findShops(null, "coffee")).thenReturn(new ShopListing(List.of(shop), null, "coffee"));

        mockMvc.perform(get("/").param("tag", "coffee"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Corner Store")))
                .andExpect(content().string(containsString("Showing shops tagged")))
                .andExpect(content().string(containsString("Clear filter")));
    }

    @Test
    void unknownTagShowsNoShopsFound() throws Exception {
        when(shopService.hasShops()).thenReturn(true);
        when(shopService.findShops(null, "no-tag")).thenReturn(new ShopListing(List.of(), null, "no-tag"));

        mockMvc.perform(get("/").param("tag", "no-tag"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No shops found.")));
    }

    @Test
    void withNoShopsThePageSaysToCreateOne() throws Exception {
        when(shopService.hasShops()).thenReturn(false);

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Create a shop to get started.")))
                .andExpect(content().string(not(containsString("No shops found."))));
    }
}
