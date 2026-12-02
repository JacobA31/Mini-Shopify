package com.minishopify.controller;

import com.minishopify.config.SecurityConfig;
import com.minishopify.dto.RegistrationForm;
import com.minishopify.exception.UsernameTakenException;
import com.minishopify.model.Role;
import com.minishopify.model.UserAccount;
import com.minishopify.service.UserAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(AccountController.class)
@Import(SecurityConfig.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserAccountService userAccountService;

    private static MockHttpServletRequestBuilder register(String username, String password, String confirm,
                                                          String role) {
        return post("/register").with(csrf())
                .param("username", username)
                .param("password", password)
                .param("confirmPassword", confirm)
                .param("role", role);
    }

    @Test
    void visitorsCanOpenTheLoginAndRegistrationPages() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("account/login"))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("account/register"));
    }

    @Test
    void visitorsSeeLogInAndRegisterInTheNav() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(content().string(containsString(">Register</a>")))
                .andExpect(content().string(not(containsString("Log out"))));
    }

    @Test
    void validRegistrationCreatesTheAccountAndGoesToLogin() throws Exception {
        when(userAccountService.register(any(RegistrationForm.class)))
                .thenReturn(new UserAccount("alice", "$2a$10$hash", Role.MERCHANT));

        mockMvc.perform(register("Alice", "password123", "password123", "MERCHANT"))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("registeredUsername", "alice"));
    }

    @Test
    void mismatchedPasswordsAreRejectedAndNotSentBack() throws Exception {
        mockMvc.perform(register("alice", "password123", "password124", "CUSTOMER"))
                .andExpect(status().isOk())
                .andExpect(view().name("account/register"))
                .andExpect(model().attributeHasFieldErrors("registrationForm", "confirmPassword"))
                .andExpect(content().string(not(containsString("password123"))));

        verify(userAccountService, never()).register(any());
    }

    @Test
    void takenUsernameShowsAClearMessage() throws Exception {
        when(userAccountService.register(any(RegistrationForm.class))).thenThrow(new UsernameTakenException("alice"));

        mockMvc.perform(register("alice", "password123", "password123", "CUSTOMER"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("registrationForm", "username"))
                .andExpect(content().string(containsString("That username is already taken")));
    }

    @Test
    void invalidFieldsAreRejected() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("username", "a b")
                        .param("password", "short")
                        .param("confirmPassword", "short"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("registrationForm", "username", "password", "role"));

        verify(userAccountService, never()).register(any());
    }

    @Test
    void passwordOver72BytesIsRejectedBecauseBcryptWouldIgnoreTheRest() throws Exception {
        String longPassword = "é".repeat(40); // 40 characters, but 80 bytes in UTF-8

        mockMvc.perform(register("alice", longPassword, longPassword, "CUSTOMER"))
                .andExpect(model().attributeHasFieldErrors("registrationForm", "password"));

        verify(userAccountService, never()).register(any());
    }

    @Test
    void registrationWithoutCsrfTokenIsForbidden() throws Exception {
        mockMvc.perform(post("/register")
                        .param("username", "alice")
                        .param("password", "password123")
                        .param("confirmPassword", "password123")
                        .param("role", "CUSTOMER"))
                .andExpect(status().isForbidden());

        verify(userAccountService, never()).register(any());
    }
}
