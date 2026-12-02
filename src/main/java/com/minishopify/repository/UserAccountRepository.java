package com.minishopify.repository;

import com.minishopify.model.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Database operations for login accounts. Usernames are stored in lowercase, so look them up
 * in lowercase too.
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

    boolean existsByUsername(String username);

}
