package com.minishopify.dto;

import com.minishopify.model.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// The registration form: a username, the password typed twice, and whether the visitor sells or buys
public class RegistrationForm {

    // Fits user_accounts.username (varchar 30). Spaces around it are trimmed before the checks.
    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 30, message = "Username must be 3 to 30 characters")
    @Pattern(regexp = "[A-Za-z0-9._-]*", message = "Username can only use letters, digits, dots, underscores and hyphens")
    private String username;

    // BCrypt only uses the first 72 bytes of a password, so longer ones are rejected
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
    private String password;

    @NotBlank(message = "Please type the password again")
    private String confirmPassword;

    @NotNull(message = "Choose merchant or customer")
    private Role role;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username == null ? null : username.trim();
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

}
