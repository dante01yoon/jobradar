package com.jobradar.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record NotificationDelivery(
        Long id,
        long userId,
        long userJobAlertId,
        long channelId,
        NotificationDeliveryStatus status,
        int attemptCount,
        Instant nextRetryAt,
        UUID claimToken,
        Instant claimUntil,
        String providerMessageId,
        String lastErrorCode,
        Instant sentAt,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public NotificationDelivery {
        if (id != null && id < 1 || userId < 1 || userJobAlertId < 1 || channelId < 1) {
            throw new IllegalArgumentException("Delivery ids must be positive");
        }
        Objects.requireNonNull(status, "status");
        if (attemptCount < 0 || version < 0) {
            throw new IllegalArgumentException("Delivery counters must not be negative");
        }
        if ((claimToken == null) != (claimUntil == null)) {
            throw new IllegalArgumentException("Delivery claim token and expiry must be set together");
        }
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (status == NotificationDeliveryStatus.SENT && sentAt == null) {
            throw new IllegalArgumentException("Sent delivery requires sentAt");
        }
    }

    public static NotificationDelivery pending(
            long userId, long alertId, long channelId, Instant now) {
        return new NotificationDelivery(
                null,
                userId,
                alertId,
                channelId,
                NotificationDeliveryStatus.PENDING,
                0,
                null,
                null,
                null,
                null,
                null,
                null,
                now,
                now,
                0);
    }

    public NotificationDelivery sent(String providerMessageId, Instant now) {
        return copy(NotificationDeliveryStatus.SENT, attemptCount + 1, null, providerMessageId, null, now, now);
    }

    public NotificationDelivery retry(String errorCode, Instant now, Duration delay) {
        return copy(
                NotificationDeliveryStatus.RETRY_WAIT,
                attemptCount + 1,
                now.plus(delay),
                null,
                errorCode,
                null,
                now);
    }

    public NotificationDelivery failed(String errorCode, Instant now) {
        return copy(NotificationDeliveryStatus.FAILED, attemptCount + 1, null, null, errorCode, null, now);
    }

    public NotificationDelivery unknown(String errorCode, Instant now) {
        return copy(NotificationDeliveryStatus.UNKNOWN, attemptCount + 1, null, null, errorCode, null, now);
    }

    private NotificationDelivery copy(
            NotificationDeliveryStatus status,
            int attemptCount,
            Instant nextRetryAt,
            String providerMessageId,
            String lastErrorCode,
            Instant sentAt,
            Instant updatedAt) {
        return new NotificationDelivery(
                id,
                userId,
                userJobAlertId,
                channelId,
                status,
                attemptCount,
                nextRetryAt,
                null,
                null,
                providerMessageId,
                lastErrorCode,
                sentAt,
                createdAt,
                updatedAt,
                version);
    }
}
