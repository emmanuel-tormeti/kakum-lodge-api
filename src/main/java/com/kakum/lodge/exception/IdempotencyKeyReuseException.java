package com.kakum.lodge.exception;

/** An Idempotency-Key that was already used for a different request; answered with 422. */
public class IdempotencyKeyReuseException extends RuntimeException {
    public IdempotencyKeyReuseException(String message) { super(message); }
}
