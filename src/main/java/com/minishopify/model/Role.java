package com.minishopify.model;

/**
 * What a {@link UserAccount} is allowed to do. Spring Security sees each one as the authority
 * {@code ROLE_<name>}, so URL rules use {@code hasRole("MERCHANT")} and {@code hasRole("CUSTOMER")}.
 */
public enum Role {

    /** Creates and manages shops and their products. */
    MERCHANT,

    /** Buys products: checks out the cart. */
    CUSTOMER

}
