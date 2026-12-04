package com.minishopify.controller;

import com.minishopify.config.SecurityConfig;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import com.minishopify.dto.ShopForm;
import com.minishopify.exception.NotShopOwnerException;
import com.minishopify.service.ShopService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@Import(SecurityConfig.class)
@WithMockUser(roles = "MERCHANT")
@WebMvcTest(ShopController.class)
class ShopControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ShopService shopService;

    @Test
    void blankShopNameReturnsFormWithValidationError() throws Exception {
        mockMvc.perform(post("/shops").with(csrf())
                        .param("name", "   ")
                        .param("description", "A small local shop"))
                .andExpect(status().isOk())
                .andExpect(view().name("shops/new"))
                .andExpect(model().attributeHasFieldErrors("shopForm", "name"));

        verify(shopService, never()).createShop(any(ShopForm.class), any());
    }

    @Test
    void validEditRedirectsToShopDetailsWithSavedMessage() throws Exception {
        when(shopService.updateShop(eq(1L), any(ShopForm.class))).thenReturn(true);

        mockMvc.perform(post("/shops/1/edit").with(csrf())
                        .param("name", "Tea Shop")
                        .param("description", "leaf tea")
                        .param("tags", "tea"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/shops/1"))
                .andExpect(flash().attribute("shopSaved", true));
    }

    @Test
    void savingWithoutChangesShowsNoSavedMessage() throws Exception {
        when(shopService.updateShop(eq(1L), any(ShopForm.class))).thenReturn(false);

        mockMvc.perform(post("/shops/1/edit").with(csrf()).param("name", "Tea Shop"))
                .andExpect(redirectedUrl("/shops/1"))
                .andExpect(flash().attributeCount(0));
    }

    @Test
    void blankNameOnEditReturnsFormWithValidationError() throws Exception {
        mockMvc.perform(post("/shops/1/edit").with(csrf()).param("name", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("shops/edit"))
                .andExpect(model().attributeHasFieldErrors("shopForm", "name"));

        verify(shopService, never()).updateShop(any(Long.class), any(ShopForm.class));
    }

    @Test
    void anotherMerchantGetsForbiddenAndCannotEdit() throws Exception {
        doThrow(new NotShopOwnerException(1L)).when(shopService).checkOwner(1L, "user");

        mockMvc.perform(get("/shops/1/edit")).andExpect(status().isForbidden());
        mockMvc.perform(get("/shops/1")).andExpect(status().isForbidden());
        mockMvc.perform(post("/shops/1/edit").with(csrf()).param("name", "Taken Over"))
                .andExpect(status().isForbidden());

        verify(shopService, never()).updateShop(any(Long.class), any(ShopForm.class));
    }
}
