package com.forwardos.tier;

/**
 * Exception thrown when a tenant exceeds their tier limits.
 */
public class TierLimitException extends RuntimeException {

    public TierLimitException(String message) {
        super(message);
    }
}
