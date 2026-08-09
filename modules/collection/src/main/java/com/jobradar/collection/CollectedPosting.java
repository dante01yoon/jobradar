package com.jobradar.collection;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

public record CollectedPosting(
        String sourceItemKey,
        String externalPostingId,
        String sourceUrl,
        String applyUrl,
        String title,
        String description,
        String location,
        String career,
        String employmentType,
        Instant publishedAt,
        Instant expiresAt,
        Map<String, Object> rawPayload) {

    public CollectedPosting {
        requireText(sourceItemKey, "sourceItemKey");
        requireText(sourceUrl, "sourceUrl");
        requireText(title, "title");
        requireText(description, "description");
        rawPayload = Map.copyOf(Objects.requireNonNull(rawPayload, "rawPayload"));
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
