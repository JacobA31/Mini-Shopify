package com.minishopify.controller;

import com.minishopify.dto.ShopListing;
import com.minishopify.service.ShopService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Home page: lists every shop A-Z, filters them by tag, and searches them by name or tag.
 */
@Controller
public class HomeController {

    private final ShopService shopService;

    public HomeController(ShopService shopService) {
        this.shopService = shopService;
    }

    @GetMapping("/")
    public String home(@RequestParam(name = "query", required = false) String query,
                       @RequestParam(name = "tag", required = false) String tag,
                       Model model) {
        ShopListing listing = shopService.findShops(query, tag);
        model.addAttribute("shops", listing.shops());
        model.addAttribute("query", listing.query());
        model.addAttribute("activeTag", listing.activeTag());
        model.addAttribute("tags", shopService.listTagNames());
        model.addAttribute("hasShops", shopService.hasShops());
        return "index";
    }

}
