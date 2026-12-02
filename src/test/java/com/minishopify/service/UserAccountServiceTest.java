package com.minishopify.service;

import com.minishopify.dto.RegistrationForm;
import com.minishopify.exception.UsernameTakenException;
import com.minishopify.model.Role;
import com.minishopify.model.UserAccount;
import com.minishopify.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit tests for registration and login lookups, with the repository mocked and a real BCrypt encoder. */
class UserAccountServiceTest {

    private UserAccountRepository repository;
    private PasswordEncoder passwordEncoder;
    private UserAccountService service;

    @BeforeEach
    void setUp() {
        repository = mock(UserAccountRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        service = new UserAccountService(repository, passwordEncoder);
    }

    private static RegistrationForm form(String username, String password, Role role) {
        RegistrationForm form = new RegistrationForm();
        form.setUsername(username);
        form.setPassword(password);
        form.setConfirmPassword(password);
        form.setRole(role);
        return form;
    }

    @Test
    void registerStoresLowercaseUsernameRoleAndABcryptHashOfThePassword() {
        when(repository.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserAccount account = service.register(form("  Alice.Smith ", "correct horse", Role.MERCHANT));

        assertThat(account.getUsername()).isEqualTo("alice.smith");
        assertThat(account.getRole()).isEqualTo(Role.MERCHANT);
        assertThat(account.getPasswordHash())
                .isNotEqualTo("correct horse")
                .startsWith("$2a$");
        assertThat(passwordEncoder.matches("correct horse", account.getPasswordHash())).isTrue();
        verify(repository).saveAndFlush(account);
    }

    @Test
    void registerRejectsAUsernameThatIsTakenInAnyCase() {
        when(repository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> service.register(form("ALICE", "password123", Role.CUSTOMER)))
                .isInstanceOf(UsernameTakenException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void registerReportsATakenUsernameWhenAnotherRegistrationWinsTheRace() {
        when(repository.saveAndFlush(any(UserAccount.class)))
                .thenThrow(new DataIntegrityViolationException("uk_user_accounts_username"));

        assertThatThrownBy(() -> service.register(form("bob", "password123", Role.CUSTOMER)))
                .isInstanceOf(UsernameTakenException.class);
    }

    @Test
    void loadUserByUsernameGivesSpringSecurityTheHashAndRole() {
        UserAccount account = new UserAccount("carol", "$2a$10$hash", Role.CUSTOMER);
        when(repository.findByUsername("carol")).thenReturn(Optional.of(account));

        UserDetails user = service.loadUserByUsername(" Carol ");

        assertThat(user.getUsername()).isEqualTo("carol");
        assertThat(user.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(user.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_CUSTOMER");
    }

    @Test
    void loadUserByUsernameFailsForAnUnknownUser() {
        when(repository.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("nobody"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void usernameExistsIgnoresCaseAndSpaces() {
        when(repository.existsByUsername("dave")).thenReturn(true);

        assertThat(service.usernameExists(" DAVE ")).isTrue();
    }
}
