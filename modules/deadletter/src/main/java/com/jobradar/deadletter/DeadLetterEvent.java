package com.jobradar.deadletter;

import java.time.Instant;
import java.util.UUID;

public record DeadLetterEvent(
        Long id,
        String originalTopic,
        int originalPartition,
        long originalOffset,
        String consumerGroup,
        UUID eventId,
        String messageKey,
        String payload,
        String exceptionClass,
        String failureMessage,
        int retryCount,
        DeadLetterStatus status,
        Instant replayClaimUntil,
        Instant createdAt,
        Instant replayedAt,
        long version) {

    public DeadLetterEvent {
        if (id != null && id < 1
                || originalPartition < 0
                || originalOffset < 0
                || retryCount < 1
                || version < 0) {
            throw new IllegalArgumentException("Dead-letter numeric values are invalid");
        }
        requireText(originalTopic, "originalTopic");
        requireText(consumerGroup, "consumerGroup");
        if (payload == null) {
            throw new IllegalArgumentException("payload must not be null");
        }
        requireText(exceptionClass, "exceptionClass");
        if (status == null || createdAt == null) {
            throw new IllegalArgumentException("Dead-letter status and createdAt are required");
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
