package com.minishopify.controller;

import com.minishopify.dto.RegistrationForm;
import com.minishopify.exception.UsernameTakenException;
import com.minishopify.service.UserAccountService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;

/**
 * The login page and registration. Spring Security itself handles the login form's POST /login
 * and POST /logout (see {@code SecurityConfig}).
 */
@Controller
public class AccountController {

    // BCrypt only uses the first 72 bytes; accented letters and emoji take more than one byte each
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserAccountService userAccountService;

    public AccountController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @GetMapping("/login")
    public String showLoginForm() {
        return "account/login";
    }

    @GetMapping("/register")
    public String showRegistrationForm(@ModelAttribute("registrationForm") RegistrationForm registrationForm) {
        return "account/register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registrationForm") RegistrationForm registrationForm,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes
    ) {
        String password = registrationForm.getPassword();
        if (!bindingResult.hasFieldErrors("password")
                && password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            bindingResult.rejectValue("password", "tooLong", "Password is too long");
        }
        if (!bindingResult.hasFieldErrors("password") && !bindingResult.hasFieldErrors("confirmPassword")
                && !password.equals(registrationForm.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "mismatch", "The passwords don't match");
        }
        if (bindingResult.hasErrors()) {
            return clearPasswords(registrationForm);
        }

        try {
            String username = userAccountService.register(registrationForm).getUsername();
            redirectAttributes.addFlashAttribute("registeredUsername", username);
            return "redirect:/login";
        } catch (UsernameTakenException e) {
            bindingResult.rejectValue("username", "taken", "That username is already taken");
            return clearPasswords(registrationForm);
        }
    }

    // Never send a password back to the browser in the re-shown form
    private static String clearPasswords(RegistrationForm form) {
        form.setPassword(null);
        form.setConfirmPassword(null);
        return "account/register";
    }

}
