package com.minishopify.controller;

import com.minishopify.config.SecurityConfig;
import com.minishopify.dto.OrderLineView;
import com.minishopify.dto.OrderView;
import com.minishopify.exception.OrderNotFoundException;
import com.minishopify.service.OrderHistoryService;
import org.junit.jupiter.api.Test;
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
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(OrderHistoryController.class)
@Import(SecurityConfig.class)
@WithMockUser(username = "alice", roles = "CUSTOMER")
class OrderHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private OrderHistoryService orderHistoryService;

    @Test
    void listsTheCustomersOrdersWithLinksToEachOne() throws Exception {
        when(orderHistoryService.getOrders("alice")).thenReturn(List.of(order()));

        mockMvc.perform(get("/orders"))
                .andExpect(status().isOk())
                .andExpect(view().name("orders/list"))
                .andExpect(content().string(containsString("Order #8")))
                .andExpect(content().string(containsString("href=\"/orders/8\"")))
                .andExpect(content().string(containsString("2026-11-27 15:30")))
                .andExpect(content().string(containsString("$34.99")));
    }

    @Test
    void customerWithNoOrdersSeesAnEmptyMessage() throws Exception {
        when(orderHistoryService.getOrders("alice")).thenReturn(List.of());

        mockMvc.perform(get("/orders"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("You haven't placed any orders yet.")))
                .andExpect(content().string(not(containsString("<table"))));
    }

    @Test
    void orderDetailsShowEachProductAndTheTotal() throws Exception {
        when(orderHistoryService.getOrder("alice", 8L)).thenReturn(order());

        mockMvc.perform(get("/orders/8"))
                .andExpect(status().isOk())
                .andExpect(view().name("orders/details"))
                .andExpect(content().string(containsString("Butter tarts")))
                .andExpect(content().string(containsString("Maple Goods")))
                .andExpect(content().string(containsString("$25.00")))
                .andExpect(content().string(containsString("Total (3 items)")))
                .andExpect(content().string(containsString("$34.99")));
    }

    @Test
    void someoneElsesOrderReturns404() throws Exception {
        when(orderHistoryService.getOrder("alice", 99L)).thenThrow(new OrderNotFoundException(99L));

        mockMvc.perform(get("/orders/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithAnonymousUser
    void visitorIsSentToTheLoginPage() throws Exception {
        mockMvc.perform(get("/orders"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        verifyNoInteractions(orderHistoryService);
    }

    @Test
    @WithMockUser(username = "maria", roles = "MERCHANT")
    void merchantIsForbidden() throws Exception {
        mockMvc.perform(get("/orders"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(orderHistoryService);
    }

    private OrderView order() {
        return new OrderView(8L, LocalDateTime.of(2026, 11, 27, 15, 30), new BigDecimal("34.99"), List.of(
                new OrderLineView(10L, "Butter tarts", 1L, "Maple Goods", 2, new BigDecimal("12.50"), false),
                new OrderLineView(11L, "Maple syrup", 1L, "Maple Goods", 1, new BigDecimal("9.99"), false)));
    }
}