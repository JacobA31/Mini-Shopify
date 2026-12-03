package com.minishopify.controller;

import com.minishopify.service.OrderHistoryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.security.Principal;

/**
 * The logged-in customer's My orders list and the details of each order.
 * SecurityConfig only lets customers in, so principal is always the customer.
 */
@Controller
public class OrderHistoryController {

    private final OrderHistoryService orderHistoryService;

    public OrderHistoryController(OrderHistoryService orderHistoryService) {
        this.orderHistoryService = orderHistoryService;
    }

    @GetMapping("/orders")
    public String orders(Principal principal, Model model) {
        model.addAttribute("orders", orderHistoryService.getOrders(principal.getName()));
        return "orders/list";
    }

    @GetMapping("/orders/{orderId}")
    public String order(@PathVariable Long orderId, Principal principal, Model model) {
        model.addAttribute("order", orderHistoryService.getOrder(principal.getName(), orderId));
        return "orders/details";
    }
}