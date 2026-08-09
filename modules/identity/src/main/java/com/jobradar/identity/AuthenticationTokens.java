package com.jobradar.identity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record AuthenticationTokens(
        SecretValue accessToken,
        Instant accessTokenExpiresAt,
        SecretValue refreshToken,
        Instant refreshTokenExpiresAt,
        UUID refreshTokenFamilyId) {

    public AuthenticationTokens {
        Objects.requireNonNull(accessToken, "accessToken");
        Objects.requireNonNull(accessTokenExpiresAt, "accessTokenExpiresAt");
        Objects.requireNonNull(refreshToken, "refreshToken");
        Objects.requireNonNull(refreshTokenExpiresAt, "refreshTokenExpiresAt");
        Objects.requireNonNull(refreshTokenFamilyId, "refreshTokenFamilyId");
    }
}
