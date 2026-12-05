package com.minishopify.controller;

import com.minishopify.config.SecurityConfig;
import com.minishopify.dto.OrderLineView;
import com.minishopify.dto.OrderView;
import com.minishopify.dto.ShopDetails;
import com.minishopify.exception.NotShopOwnerException;
import com.minishopify.exception.ShopNotFoundException;
import com.minishopify.service.MerchantDashboardService;
import com.minishopify.service.ShopService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MerchantDashboardController.class)
@Import(SecurityConfig.class)
@WithMockUser(username = "alice", roles = "MERCHANT")
class MerchantDashboardControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private MerchantDashboardService dashboardService;
    @MockitoBean
    private ShopService shopService;

    @Test
    void dashboardLinksToEveryManagementPage() throws Exception {
        when(dashboardService.getShops("alice")).thenReturn(List.of(shop()));

        mvc.perform(get("/merchant/shops"))
                .andExpect(status().isOk()).andExpect(view().name("merchant/shops"))
                .andExpect(content().string(containsString("Book shop")))
                .andExpect(content().string(containsString("href=\"/merchant/shops\"")))
                .andExpect(content().string(containsString("href=\"/shops/1\"")))
                .andExpect(content().string(containsString("href=\"/shops/1/products\"")))
                .andExpect(content().string(containsString("href=\"/shops/1/edit\"")))
                .andExpect(content().string(containsString("href=\"/shops/1/orders\"")));
    }

    @Test
    void noShopsShowsAnEmptyMessageAndCreateLink() throws Exception {
        when(dashboardService.getShops("alice")).thenReturn(List.of());

        mvc.perform(get("/merchant/shops")).andExpect(status().isOk())
                .andExpect(content().string(containsString("You haven't created any shops yet.")))
                .andExpect(content().string(containsString("href=\"/shops/new\"")));
    }

    @Test
    void ordersPageShowsPurchasedItemsAndShopTotal() throws Exception {
        OrderLineView line = new OrderLineView(10L, "Notebook", 1L, "Book shop", 2,
                new BigDecimal("10.00"), false);
        when(dashboardService.getShopOrders(1L, "alice")).thenReturn(List.of(new OrderView(8L,
                LocalDateTime.of(2026, 12, 5, 12, 0), new BigDecimal("20.00"), List.of(line))));
        when(shopService.getShopDetails(1L)).thenReturn(shop());

        mvc.perform(get("/shops/1/orders"))
                .andExpect(status().isOk()).andExpect(view().name("merchant/orders"))
                .andExpect(content().string(containsString("Orders for Book shop")))
                .andExpect(content().string(containsString("Order #8")))
                .andExpect(content().string(containsString("2026-12-05 12:00")))
                .andExpect(content().string(containsString("Notebook")))
                .andExpect(content().string(containsString("Shop total (2 items)")))
                .andExpect(content().string(containsString("$20.00")));
    }

    @Test
    void noOrdersShowsAnEmptyMessage() throws Exception {
        when(dashboardService.getShopOrders(1L, "alice")).thenReturn(List.of());
        when(shopService.getShopDetails(1L)).thenReturn(shop());

        mvc.perform(get("/shops/1/orders")).andExpect(status().isOk())
                .andExpect(content().string(containsString("No orders have been placed in this shop yet.")));
    }

    @Test
    void anotherOwnersShopReturns403BeforeDetailsAreLoaded() throws Exception {
        when(dashboardService.getShopOrders(2L, "alice")).thenThrow(new NotShopOwnerException(2L));
        mvc.perform(get("/shops/2/orders")).andExpect(status().isForbidden());
        verifyNoInteractions(shopService);
    }

    @Test
    void missingShopReturns404() throws Exception {
        when(dashboardService.getShopOrders(99L, "alice")).thenThrow(new ShopNotFoundException(99L));
        mvc.perform(get("/shops/99/orders")).andExpect(status().isNotFound());
        verifyNoInteractions(shopService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/merchant/shops", "/shops/1/orders"})
    @WithAnonymousUser
    void visitorMustLogIn(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        verifyNoInteractions(dashboardService, shopService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/merchant/shops", "/shops/1/orders"})
    @WithMockUser(username = "customer", roles = "CUSTOMER")
    void customerCannotOpenMerchantPages(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isForbidden());
        verifyNoInteractions(dashboardService, shopService);
    }

    private ShopDetails shop() {
        return new ShopDetails(1L, "Book shop", "Books and stationery", List.of());
    }
}
