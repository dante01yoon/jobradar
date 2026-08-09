package com.jobradar.identity;

import java.time.Instant;
import java.util.Objects;

public record EmailVerification(
        Long id,
        long userId,
        String tokenHash,
        EmailVerificationStatus status,
        Instant expiresAt,
        Instant usedAt,
        Instant createdAt,
        long version) {

    public EmailVerification {
        if (id != null && id < 1 || userId < 1) {
            throw new IllegalArgumentException("Verification ids must be positive");
        }
        if (tokenHash == null || tokenHash.length() != 64) {
            throw new IllegalArgumentException("Verification token hash must be SHA-256");
        }
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(expiresAt, "expiresAt");
        Objects.requireNonNull(createdAt, "createdAt");
        if (status == EmailVerificationStatus.VERIFIED && usedAt == null) {
            throw new IllegalArgumentException("Verified token needs a used timestamp");
        }
        if (version < 0) {
            throw new IllegalArgumentException("Verification version must not be negative");
        }
    }

    public static EmailVerification pending(
            long userId, String tokenHash, Instant now, Instant expiresAt) {
        if (!expiresAt.isAfter(now)) {
            throw new IllegalArgumentException("Verification expiry must be in the future");
        }
        return new EmailVerification(
                null,
                userId,
                tokenHash,
                EmailVerificationStatus.PENDING,
                expiresAt,
                null,
                now,
                0);
    }

    public EmailVerification withId(long id) {
        return new EmailVerification(
                id, userId, tokenHash, status, expiresAt, usedAt, createdAt, version);
    }

    public EmailVerification verify(Instant now) {
        if (status != EmailVerificationStatus.PENDING) {
            throw new IllegalStateException("Verification token is no longer pending");
        }
        if (!expiresAt.isAfter(now)) {
            throw new IllegalStateException("Verification token has expired");
        }
        return new EmailVerification(
                id,
                userId,
                tokenHash,
                EmailVerificationStatus.VERIFIED,
                expiresAt,
                now,
                createdAt,
                version);
    }

    public EmailVerification expire(Instant now) {
        if (status != EmailVerificationStatus.PENDING) {
            return this;
        }
        return new EmailVerification(
                id,
                userId,
                tokenHash,
                EmailVerificationStatus.EXPIRED,
                expiresAt,
                null,
                createdAt,
                version);
    }
}
