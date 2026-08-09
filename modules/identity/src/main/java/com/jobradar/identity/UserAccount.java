package com.jobradar.identity;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

public record UserAccount(
        Long id,
        String email,
        String normalizedEmail,
        String passwordHash,
        UserRole role,
        UserStatus status,
        Instant emailVerifiedAt,
        Instant disabledAt,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public UserAccount {
        if (id != null && id < 1) {
            throw new IllegalArgumentException("User id must be positive");
        }
        requireText(email, "email");
        requireText(normalizedEmail, "normalizedEmail");
        requireText(passwordHash, "passwordHash");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (status == UserStatus.ACTIVE && emailVerifiedAt == null) {
            throw new IllegalArgumentException("Active user must have a verified email");
        }
        if (status == UserStatus.DISABLED && disabledAt == null) {
            throw new IllegalArgumentException("Disabled user needs a disabled timestamp");
        }
        if (version < 0) {
            throw new IllegalArgumentException("User version must not be negative");
        }
    }

    public static UserAccount signup(
            String email, String passwordHash, UserRole role, Instant now) {
        String normalized = normalizeEmail(email);
        return new UserAccount(
                null,
                normalized,
                normalized,
                passwordHash,
                role,
                UserStatus.PENDING_VERIFICATION,
                null,
                null,
                now,
                now,
                0);
    }

    public UserAccount withId(long id) {
        return copy(id, status, emailVerifiedAt, disabledAt, updatedAt, version);
    }

    public UserAccount verifyEmail(Instant now) {
        if (status == UserStatus.DISABLED) {
            throw new IllegalStateException("Disabled user cannot verify email");
        }
        if (status == UserStatus.ACTIVE) {
            return this;
        }
        return copy(id, UserStatus.ACTIVE, now, null, now, version);
    }

    public UserAccount disable(Instant now) {
        if (status == UserStatus.DISABLED) {
            return this;
        }
        return copy(id, UserStatus.DISABLED, emailVerifiedAt, now, now, version);
    }

    public boolean canLogin() {
        return status == UserStatus.ACTIVE;
    }

    public static String normalizeEmail(String value) {
        requireText(value, "email");
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .trim()
                .toLowerCase(Locale.ROOT);
        int separator = normalized.indexOf('@');
        if (normalized.length() > 320
                || separator <= 0
                || separator == normalized.length() - 1
                || normalized.indexOf('@') != normalized.lastIndexOf('@')) {
            throw new IllegalArgumentException("Email address is invalid");
        }
        return normalized;
    }

    private UserAccount copy(
            Long id,
            UserStatus status,
            Instant emailVerifiedAt,
            Instant disabledAt,
            Instant updatedAt,
            long version) {
        return new UserAccount(
                id,
                email,
                normalizedEmail,
                passwordHash,
                role,
                status,
                emailVerifiedAt,
                disabledAt,
                createdAt,
                updatedAt,
                version);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
