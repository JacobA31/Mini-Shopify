package com.minishopify.controller;

import com.minishopify.dto.ProductDetails;
import com.minishopify.exception.ProductNotFoundException;
import com.minishopify.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.minishopify.config.SecurityConfig;
import org.springframework.context.annotation.Import;

@WebMvcTest(ProductDetailsController.class)
@Import(SecurityConfig.class)
class ProductDetailsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    private ProductDetails details(boolean hasImage, int inventory) {
        return new ProductDetails(5L, "Dark Roast", "Fresh beans", new BigDecimal("12.50"),
            inventory, hasImage, 1L, "Coffee Corner");
    }

    @Test
    void detailsPageShowsTheProductItsPictureAndAnAddToCartForm() throws Exception {
        when(productService.getProductDetails(5L)).thenReturn(details(true, 5));

        mockMvc.perform(get("/products/5"))
            .andExpect(status().isOk())
            .andExpect(view().name("products/details"))
            .andExpect(content().string(containsString("Dark Roast")))
            .andExpect(content().string(containsString("/products/5/image")))
            .andExpect(content().string(containsString("/cart/add")));
    }

    @Test
    void productWithoutPictureShowsThePlaceholder() throws Exception {
        when(productService.getProductDetails(5L)).thenReturn(details(false, 5));

        mockMvc.perform(get("/products/5"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("/images/placeholder.svg")))
            .andExpect(content().string(not(containsString("/products/5/image"))));
    }

    @Test
    void outOfStockProductHasNoAddToCartForm() throws Exception {
        when(productService.getProductDetails(5L)).thenReturn(details(true, 0));

        mockMvc.perform(get("/products/5"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Out of stock")))
            .andExpect(content().string(not(containsString("/cart/add"))));
    }

    @Test
    void unknownProductReturnsNotFound() throws Exception {
        when(productService.getProductDetails(99L)).thenThrow(new ProductNotFoundException(99L));

        mockMvc.perform(get("/products/99"))
            .andExpect(status().isNotFound());
    }
}
