package com.minishopify.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.minishopify.service.OrderHistoryService;

/** The logged-in customer's My orders list and the details of each order. */
@Controller
public class OrderHistoryController {

    private final OrderHistoryService orderHistoryService;

    public OrderHistoryController(OrderHistoryService orderHistoryService) {
        this.orderHistoryService = orderHistoryService;
    }

    @GetMapping("/orders")
    public String orders(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        model.addAttribute("orders", orderHistoryService.getOrders(principal.getName()));
        return "orders/list";
    }

    @GetMapping("/orders/{orderId}")
    public String order(@PathVariable Long orderId, Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        model.addAttribute("order", orderHistoryService.getOrder(principal.getName(), orderId));
        return "orders/details";
    }
}