package com.jobradar.identity;

public final class VerificationRateLimitedException extends RuntimeException {
    public VerificationRateLimitedException() {
        super("Email verification resend limit exceeded");
    }
}
