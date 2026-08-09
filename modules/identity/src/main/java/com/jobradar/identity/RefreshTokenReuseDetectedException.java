package com.jobradar.identity;

public final class RefreshTokenReuseDetectedException extends RuntimeException {
    public RefreshTokenReuseDetectedException() {
        super("Refresh token reuse was detected and its family was revoked");
    }
}
