package com.jobradar.notification;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record UserJobAlert(
        Long id,
        long userId,
        long jobPostingId,
        UUID sourceEventId,
        String eventType,
        long postingVersion,
        String title,
        String postingStatus,
        Instant readAt,
        Instant createdAt,
        long version) {

    public UserJobAlert {
        if (id != null && id < 1 || userId < 1 || jobPostingId < 1) {
            throw new IllegalArgumentException("Alert ids must be positive");
        }
        Objects.requireNonNull(sourceEventId, "sourceEventId");
        requireText(eventType, "eventType");
        if (postingVersion < 1) {
            throw new IllegalArgumentException("Posting version must be positive");
        }
        requireText(title, "title");
        requireText(postingStatus, "postingStatus");
        Objects.requireNonNull(createdAt, "createdAt");
        if (version < 0) {
            throw new IllegalArgumentException("Alert version must not be negative");
        }
    }

    public static UserJobAlert create(
            long userId,
            long jobPostingId,
            UUID sourceEventId,
            String eventType,
            long postingVersion,
            String title,
            String postingStatus,
            Instant now) {
        return new UserJobAlert(
                null,
                userId,
                jobPostingId,
                sourceEventId,
                eventType,
                postingVersion,
                title,
                postingStatus,
                null,
                now,
                0);
    }

    public UserJobAlert markRead(Instant now) {
        if (readAt != null) {
            return this;
        }
        return new UserJobAlert(
                id,
                userId,
                jobPostingId,
                sourceEventId,
                eventType,
                postingVersion,
                title,
                postingStatus,
                now,
                createdAt,
                version);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
