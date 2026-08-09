package com.jobradar.notification;

import java.time.Instant;
import java.util.Objects;

public record NotificationChannel(
        Long id,
        long userId,
        NotificationChannelType type,
        String encryptedDestination,
        String maskedDestination,
        int keyVersion,
        NotificationChannelStatus status,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public NotificationChannel {
        if (id != null && id < 1 || userId < 1) {
            throw new IllegalArgumentException("Notification channel ids must be positive");
        }
        Objects.requireNonNull(type, "type");
        requireText(encryptedDestination, "encryptedDestination");
        requireText(maskedDestination, "maskedDestination");
        if (keyVersion < 1) {
            throw new IllegalArgumentException("Encryption key version must be positive");
        }
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) {
            throw new IllegalArgumentException("Channel version must not be negative");
        }
    }

    public static NotificationChannel active(
            long userId,
            NotificationChannelType type,
            String encryptedDestination,
            String maskedDestination,
            int keyVersion,
            Instant now) {
        return new NotificationChannel(
                null,
                userId,
                type,
                encryptedDestination,
                maskedDestination,
                keyVersion,
                NotificationChannelStatus.ACTIVE,
                now,
                now,
                0);
    }

    public NotificationChannel disable(Instant now) {
        return new NotificationChannel(
                id,
                userId,
                type,
                encryptedDestination,
                maskedDestination,
                keyVersion,
                NotificationChannelStatus.DISABLED,
                createdAt,
                now,
                version);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
