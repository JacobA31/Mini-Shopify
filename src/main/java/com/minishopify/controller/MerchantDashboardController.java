package com.minishopify.controller;

import com.minishopify.service.MerchantDashboardService;
import com.minishopify.service.ShopService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.security.Principal;

/** The logged-in merchant's management pages. */
@Controller
public class MerchantDashboardController {

    private final MerchantDashboardService dashboardService;
    private final ShopService shopService;

    public MerchantDashboardController(MerchantDashboardService dashboardService, ShopService shopService) {
        this.dashboardService = dashboardService;
        this.shopService = shopService;
    }

    @GetMapping("/merchant/shops")
    public String shops(Principal principal, Model model) {
        model.addAttribute("shops", dashboardService.getShops(principal.getName()));
        return "merchant/shops";
    }

    @GetMapping("/shops/{shopId}/orders")
    public String orders(@PathVariable Long shopId, Principal principal, Model model) {
        // The service checks ownership before loading any order or shop details for this page.
        model.addAttribute("orders", dashboardService.getShopOrders(shopId, principal.getName()));
        model.addAttribute("shop", shopService.getShopDetails(shopId));
        return "merchant/orders";
    }
}
