package com.minishopify.controller;

import com.minishopify.service.ProductService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Customer-facing details page of one product. */
@Controller
public class ProductDetailsController {

    private final ProductService productService;

    public ProductDetailsController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/products/{productId}")
    public String showProductDetails(@PathVariable Long productId, Model model) {
        model.addAttribute("product", productService.getProductDetails(productId));
        return "products/details";
    }
}
