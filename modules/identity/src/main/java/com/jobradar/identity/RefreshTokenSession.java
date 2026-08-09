package com.jobradar.identity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record RefreshTokenSession(
        Long id,
        long userId,
        UUID familyId,
        String tokenHash,
        RefreshTokenStatus status,
        Instant expiresAt,
        Long rotatedToId,
        Instant lastUsedAt,
        Instant revokedAt,
        Instant createdAt,
        long version) {

    public RefreshTokenSession {
        if (id != null && id < 1 || userId < 1) {
            throw new IllegalArgumentException("Refresh token ids must be positive");
        }
        Objects.requireNonNull(familyId, "familyId");
        if (tokenHash == null || tokenHash.length() != 64) {
            throw new IllegalArgumentException("Refresh token hash must be SHA-256");
        }
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(expiresAt, "expiresAt");
        Objects.requireNonNull(createdAt, "createdAt");
        if (status == RefreshTokenStatus.ROTATED && rotatedToId == null) {
            throw new IllegalArgumentException("Rotated token needs its replacement id");
        }
        if ((status == RefreshTokenStatus.REVOKED
                        || status == RefreshTokenStatus.REUSE_DETECTED)
                && revokedAt == null) {
            throw new IllegalArgumentException("Revoked token needs a timestamp");
        }
        if (version < 0) {
            throw new IllegalArgumentException("Refresh token version must not be negative");
        }
    }

    public static RefreshTokenSession active(
            long userId, UUID familyId, String tokenHash, Instant now, Instant expiresAt) {
        if (!expiresAt.isAfter(now)) {
            throw new IllegalArgumentException("Refresh expiry must be in the future");
        }
        return new RefreshTokenSession(
                null,
                userId,
                familyId,
                tokenHash,
                RefreshTokenStatus.ACTIVE,
                expiresAt,
                null,
                null,
                null,
                now,
                0);
    }

    public RefreshTokenSession withId(long id) {
        return copy(id, status, rotatedToId, lastUsedAt, revokedAt, version);
    }

    public boolean isUsableAt(Instant now) {
        return status == RefreshTokenStatus.ACTIVE && expiresAt.isAfter(now);
    }

    public RefreshTokenSession rotateTo(long replacementId, Instant now) {
        if (!isUsableAt(now)) {
            throw new IllegalStateException("Refresh token is not active");
        }
        return copy(id, RefreshTokenStatus.ROTATED, replacementId, now, null, version);
    }

    public RefreshTokenSession detectReuse(Instant now) {
        if (status != RefreshTokenStatus.ROTATED) {
            throw new IllegalStateException("Only rotated tokens can be reused");
        }
        return copy(
                id,
                RefreshTokenStatus.REUSE_DETECTED,
                rotatedToId,
                lastUsedAt,
                now,
                version);
    }

    public RefreshTokenSession revoke(Instant now) {
        if (status == RefreshTokenStatus.REVOKED
                || status == RefreshTokenStatus.REUSE_DETECTED) {
            return this;
        }
        return copy(id, RefreshTokenStatus.REVOKED, rotatedToId, lastUsedAt, now, version);
    }

    private RefreshTokenSession copy(
            Long id,
            RefreshTokenStatus status,
            Long rotatedToId,
            Instant lastUsedAt,
            Instant revokedAt,
            long version) {
        return new RefreshTokenSession(
                id,
                userId,
                familyId,
                tokenHash,
                status,
                expiresAt,
                rotatedToId,
                lastUsedAt,
                revokedAt,
                createdAt,
                version);
    }
}
