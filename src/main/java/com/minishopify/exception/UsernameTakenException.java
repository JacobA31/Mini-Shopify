package com.minishopify.exception;

/** Thrown when someone registers with a username that already has an account. */
public class UsernameTakenException extends RuntimeException {

    public UsernameTakenException(String username) {
        super("The username " + username + " is already taken");
    }

}
