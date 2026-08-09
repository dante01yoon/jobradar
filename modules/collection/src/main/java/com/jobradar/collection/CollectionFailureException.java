package com.jobradar.collection;

public final class CollectionFailureException extends RuntimeException {

    private final String code;
    private final boolean retryable;

    public CollectionFailureException(String code, String message, boolean retryable) {
        super(message);
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Failure code must not be blank");
        }
        this.code = code;
        this.retryable = retryable;
    }

    public CollectionFailureException(
            String code, String message, boolean retryable, Throwable cause) {
        super(message, cause);
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Failure code must not be blank");
        }
        this.code = code;
        this.retryable = retryable;
    }

    public String code() {
        return code;
    }

    public boolean retryable() {
        return retryable;
    }
}
