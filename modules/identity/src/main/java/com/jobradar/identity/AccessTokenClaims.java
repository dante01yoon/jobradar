package com.jobradar.identity;

import java.time.Instant;
import java.util.UUID;

public record AccessTokenClaims(
        long userId, UserRole role, UUID tokenId, Instant issuedAt, Instant expiresAt) {}
