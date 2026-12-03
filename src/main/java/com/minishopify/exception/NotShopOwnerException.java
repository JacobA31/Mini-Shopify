package com.minishopify.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a merchant tries to manage a shop that belongs to another merchant.
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class NotShopOwnerException extends RuntimeException {

    public NotShopOwnerException(Long shopId) {
        super("Only the owner can manage shop " + shopId);
    }
}
