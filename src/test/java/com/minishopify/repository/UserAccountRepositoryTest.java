package com.minishopify.repository;

import com.minishopify.model.Role;
import com.minishopify.model.UserAccount;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against the user_accounts table created by the V2 migration. */
@DataJpaTest
class UserAccountRepositoryTest {

    @Autowired
    private UserAccountRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void savedAccountIsFoundByUsernameWithItsRoleStoredAsText() {
        repository.saveAndFlush(new UserAccount("erin", "$2a$10$hash", Role.MERCHANT));

        UserAccount found = repository.findByUsername("erin").orElseThrow();

        assertThat(found.getRole()).isEqualTo(Role.MERCHANT);
        assertThat(found.getPasswordHash()).isEqualTo("$2a$10$hash");
        assertThat(repository.existsByUsername("erin")).isTrue();
        assertThat(repository.existsByUsername("frank")).isFalse();
        assertThat(jdbc.queryForObject("select role from user_accounts where username = 'erin'", String.class))
                .isEqualTo("MERCHANT");
    }

    @Test
    void databaseRejectsADuplicateUsername() {
        repository.saveAndFlush(new UserAccount("grace", "$2a$10$hash", Role.CUSTOMER));

        assertThatThrownBy(() -> repository.saveAndFlush(new UserAccount("grace", "$2a$10$other", Role.MERCHANT)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
