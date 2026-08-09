package com.jobradar.posting;

import java.time.Instant;
import java.util.Objects;

public record JobPostingSource(
        Long id,
        long jobPostingId,
        long jobSourceId,
        String externalPostingId,
        String sourceItemKey,
        String canonicalUrl,
        JobPostingSourceStatus status,
        String identityFingerprint,
        String contentHash,
        long lastSeenGeneration,
        Instant firstSeenAt,
        Instant lastSeenAt,
        long version) {

    public JobPostingSource {
        if (id != null && id < 1 || jobPostingId < 1 || jobSourceId < 1) {
            throw new IllegalArgumentException("Posting source ids must be positive");
        }
        requireText(sourceItemKey, "sourceItemKey");
        requireText(canonicalUrl, "canonicalUrl");
        requireText(identityFingerprint, "identityFingerprint");
        requireText(contentHash, "contentHash");
        Objects.requireNonNull(status, "status");
        if (lastSeenGeneration < 1 || version < 0) {
            throw new IllegalArgumentException("Posting source versions are invalid");
        }
        Objects.requireNonNull(firstSeenAt, "firstSeenAt");
        Objects.requireNonNull(lastSeenAt, "lastSeenAt");
    }

    public static JobPostingSource observeNew(
            long jobPostingId,
            long jobSourceId,
            NormalizedPosting posting,
            long generation,
            Instant now) {
        return new JobPostingSource(
                null,
                jobPostingId,
                jobSourceId,
                posting.externalPostingId(),
                posting.sourceItemKey(),
                posting.canonicalUrl(),
                JobPostingSourceStatus.ACTIVE,
                posting.identityFingerprint(),
                posting.contentHash(),
                generation,
                now,
                now,
                0);
    }

    public JobPostingSource withId(long id) {
        return copy(
                id,
                externalPostingId,
                sourceItemKey,
                canonicalUrl,
                status,
                identityFingerprint,
                contentHash,
                lastSeenGeneration,
                lastSeenAt,
                version);
    }

    public JobPostingSource observe(NormalizedPosting posting, long generation, Instant now) {
        if (generation <= lastSeenGeneration) {
            return this;
        }
        return copy(
                id,
                posting.externalPostingId(),
                posting.sourceItemKey(),
                posting.canonicalUrl(),
                JobPostingSourceStatus.ACTIVE,
                posting.identityFingerprint(),
                posting.contentHash(),
                generation,
                now,
                version);
    }

    public JobPostingSource markMissing(Instant now) {
        JobPostingSourceStatus next = switch (status) {
            case ACTIVE -> JobPostingSourceStatus.MISSING_1;
            case MISSING_1 -> JobPostingSourceStatus.MISSING_2;
            case MISSING_2 -> JobPostingSourceStatus.CLOSED;
            case CLOSED -> JobPostingSourceStatus.CLOSED;
        };
        if (next == status) {
            return this;
        }
        return copy(
                id,
                externalPostingId,
                sourceItemKey,
                canonicalUrl,
                next,
                identityFingerprint,
                contentHash,
                lastSeenGeneration,
                lastSeenAt,
                version);
    }

    public boolean isActive() {
        return status == JobPostingSourceStatus.ACTIVE;
    }

    private JobPostingSource copy(
            Long id,
            String externalPostingId,
            String sourceItemKey,
            String canonicalUrl,
            JobPostingSourceStatus status,
            String identityFingerprint,
            String contentHash,
            long lastSeenGeneration,
            Instant lastSeenAt,
            long version) {
        return new JobPostingSource(
                id,
                jobPostingId,
                jobSourceId,
                externalPostingId,
                sourceItemKey,
                canonicalUrl,
                status,
                identityFingerprint,
                contentHash,
                lastSeenGeneration,
                firstSeenAt,
                lastSeenAt,
                version);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
