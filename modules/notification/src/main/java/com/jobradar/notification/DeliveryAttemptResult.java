package com.jobradar.notification;

import java.time.Duration;

public record DeliveryAttemptResult(
        DeliveryAttemptKind kind,
        String providerMessageId,
        String errorCode,
        Duration retryAfter) {

    public static DeliveryAttemptResult sent(String providerMessageId) {
        return new DeliveryAttemptResult(
                DeliveryAttemptKind.SENT, providerMessageId, null, null);
    }

    public static DeliveryAttemptResult retryable(String errorCode, Duration retryAfter) {
        return new DeliveryAttemptResult(
                DeliveryAttemptKind.RETRYABLE_FAILURE,
                null,
                errorCode,
                retryAfter == null ? Duration.ofMinutes(1) : retryAfter);
    }

    public static DeliveryAttemptResult permanent(String errorCode) {
        return new DeliveryAttemptResult(
                DeliveryAttemptKind.PERMANENT_FAILURE, null, errorCode, null);
    }

    public static DeliveryAttemptResult unknown(String errorCode) {
        return new DeliveryAttemptResult(
                DeliveryAttemptKind.UNKNOWN, null, errorCode, null);
    }
}
