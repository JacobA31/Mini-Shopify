package com.minishopify.service;

import com.minishopify.dto.RegistrationForm;
import com.minishopify.exception.UsernameTakenException;
import com.minishopify.model.UserAccount;
import com.minishopify.repository.UserAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Registers merchant and customer accounts, and loads them for Spring Security's form login.
 *
 * <p>Usernames are compared in lowercase. Passwords are only ever stored as hashes made by the
 * {@link PasswordEncoder} (BCrypt, see {@code SecurityConfig}).
 */
@Service
public class UserAccountService implements UserDetailsService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAccountService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Creates the account, or throws UsernameTakenException if the username already has one
    @Transactional
    public UserAccount register(RegistrationForm form) {
        String username = normalize(form.getUsername());
        if (userAccountRepository.existsByUsername(username)) {
            throw new UsernameTakenException(username);
        }

        UserAccount account = new UserAccount(username, passwordEncoder.encode(form.getPassword()), form.getRole());
        try {
            // Flush now so two registrations racing for the same name fail here, not at commit
            return userAccountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException e) {
            throw new UsernameTakenException(username);
        }
    }

    @Transactional(readOnly = true)
    public boolean usernameExists(String username) {
        return userAccountRepository.existsByUsername(normalize(username));
    }

    // Called by Spring Security when someone logs in
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        UserAccount account = userAccountRepository.findByUsername(normalize(username))
                .orElseThrow(() -> new UsernameNotFoundException("No account for " + username));
        return User.withUsername(account.getUsername())
                .password(account.getPasswordHash())
                .roles(account.getRole().name())
                .build();
    }

    private static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

}
