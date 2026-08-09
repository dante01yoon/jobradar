package com.jobradar.identity;

public final class InvalidVerificationTokenException extends RuntimeException {
    public InvalidVerificationTokenException() {
        super("Email verification token is invalid or expired");
    }
}
