package com.jobradar.identity;

import java.time.Instant;

public record IssuedAccessToken(SecretValue token, Instant expiresAt) {}
