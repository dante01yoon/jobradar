package com.jobradar.scheduling;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record CrawlRun(
        Long id,
        long jobSourceId,
        long generation,
        UUID correlationId,
        CrawlRunStatus status,
        CrawlResult result,
        int itemCount,
        String adapterVersion,
        long processingCursor,
        String processingOwner,
        Instant processingLeaseUntil,
        String errorCode,
        String errorMessage,
        Instant requestedAt,
        Instant collectionStartedAt,
        Instant collectedAt,
        Instant processedAt,
        Instant updatedAt,
        long version) {

    public CrawlRun {
        if (id != null && id < 1) {
            throw new IllegalArgumentException("Crawl run id must be positive");
        }
        if (jobSourceId < 1 || generation < 1) {
            throw new IllegalArgumentException("Source id and generation must be positive");
        }
        Objects.requireNonNull(correlationId, "correlationId");
        Objects.requireNonNull(status, "status");
        if (itemCount < 0 || processingCursor < 0) {
            throw new IllegalArgumentException("Counts must not be negative");
        }
        if ((processingOwner == null) != (processingLeaseUntil == null)) {
            throw new IllegalArgumentException("Processing owner and lease expiry must be set together");
        }
        Objects.requireNonNull(requestedAt, "requestedAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) {
            throw new IllegalArgumentException("Crawl run version must not be negative");
        }
    }

    public static CrawlRun requested(
            long jobSourceId, long generation, UUID correlationId, Instant now) {
        Objects.requireNonNull(now, "now");
        return new CrawlRun(
                null,
                jobSourceId,
                generation,
                correlationId,
                CrawlRunStatus.REQUESTED,
                null,
                0,
                null,
                0,
                null,
                null,
                null,
                null,
                now,
                null,
                null,
                null,
                now,
                0);
    }

    public CrawlRun withId(long id) {
        return copy(
                id,
                status,
                result,
                itemCount,
                adapterVersion,
                processingCursor,
                processingOwner,
                processingLeaseUntil,
                errorCode,
                errorMessage,
                collectionStartedAt,
                collectedAt,
                processedAt,
                updatedAt,
                version);
    }

    public CrawlRun startCollection(Instant now) {
        requireStatus(CrawlRunStatus.REQUESTED);
        return copy(
                id,
                CrawlRunStatus.COLLECTING,
                null,
                0,
                null,
                processingCursor,
                null,
                null,
                null,
                null,
                now,
                null,
                null,
                now,
                version);
    }

    public CrawlRun completeCollection(
            CrawlResult result, int itemCount, String adapterVersion, Instant now) {
        requireStatus(CrawlRunStatus.COLLECTING);
        Objects.requireNonNull(result, "result");
        if (itemCount < 0) {
            throw new IllegalArgumentException("Item count must not be negative");
        }
        requireText(adapterVersion, "adapterVersion");
        CrawlRunStatus completedStatus = result == CrawlResult.FULL_SUCCESS
                ? CrawlRunStatus.COLLECTED_FULL
                : CrawlRunStatus.COLLECTED_PARTIAL;
        return copy(
                id,
                completedStatus,
                result,
                itemCount,
                adapterVersion,
                processingCursor,
                null,
                null,
                null,
                null,
                collectionStartedAt,
                now,
                null,
                now,
                version);
    }

    public CrawlRun failCollection(String errorCode, String errorMessage, Instant now) {
        requireStatus(CrawlRunStatus.COLLECTING);
        requireText(errorCode, "errorCode");
        requireText(errorMessage, "errorMessage");
        return copy(
                id,
                CrawlRunStatus.FAILED,
                null,
                0,
                null,
                processingCursor,
                null,
                null,
                errorCode,
                errorMessage,
                collectionStartedAt,
                null,
                now,
                now,
                version);
    }

    public CrawlRun startProcessing(String owner, Instant now, Instant leaseUntil) {
        if (status != CrawlRunStatus.COLLECTED_FULL && status != CrawlRunStatus.COLLECTED_PARTIAL) {
            throw new IllegalStateException("Cannot start processing from " + status);
        }
        requireText(owner, "owner");
        Objects.requireNonNull(now, "now");
        if (leaseUntil == null || !leaseUntil.isAfter(now)) {
            throw new IllegalArgumentException("Processing lease must expire after now");
        }
        return copy(
                id,
                CrawlRunStatus.PROCESSING,
                result,
                itemCount,
                adapterVersion,
                processingCursor,
                owner,
                leaseUntil,
                null,
                null,
                collectionStartedAt,
                collectedAt,
                null,
                now,
                version);
    }

    public CrawlRun advanceProcessing(
            String owner, long cursor, Instant now, Instant leaseUntil) {
        requireStatus(CrawlRunStatus.PROCESSING);
        requireText(owner, "owner");
        if (!Objects.equals(processingOwner, owner)) {
            throw new IllegalStateException("Processing run is owned by another worker");
        }
        if (cursor < processingCursor) {
            throw new IllegalArgumentException("Processing cursor cannot move backwards");
        }
        if (leaseUntil == null || !leaseUntil.isAfter(now)) {
            throw new IllegalArgumentException("Processing lease must expire after now");
        }
        return copy(
                id,
                status,
                result,
                itemCount,
                adapterVersion,
                cursor,
                owner,
                leaseUntil,
                errorCode,
                errorMessage,
                collectionStartedAt,
                collectedAt,
                processedAt,
                now,
                version);
    }

    public boolean isProcessingOwner(String owner, Instant now) {
        return status == CrawlRunStatus.PROCESSING
                && Objects.equals(processingOwner, owner)
                && processingLeaseUntil != null
                && processingLeaseUntil.isAfter(now);
    }

    public CrawlRun completeProcessing(Instant now) {
        requireStatus(CrawlRunStatus.PROCESSING);
        return copy(
                id,
                CrawlRunStatus.PROCESSED,
                result,
                itemCount,
                adapterVersion,
                processingCursor,
                null,
                null,
                null,
                null,
                collectionStartedAt,
                collectedAt,
                now,
                now,
                version);
    }

    public CrawlRun markStale(Instant now) {
        if (status != CrawlRunStatus.COLLECTED_FULL
                && status != CrawlRunStatus.COLLECTED_PARTIAL
                && status != CrawlRunStatus.PROCESSING) {
            throw new IllegalStateException("Cannot mark stale from " + status);
        }
        return copy(
                id,
                CrawlRunStatus.STALE,
                result,
                itemCount,
                adapterVersion,
                processingCursor,
                null,
                null,
                null,
                null,
                collectionStartedAt,
                collectedAt,
                now,
                now,
                version);
    }

    private CrawlRun copy(
            Long id,
            CrawlRunStatus status,
            CrawlResult result,
            int itemCount,
            String adapterVersion,
            long processingCursor,
            String processingOwner,
            Instant processingLeaseUntil,
            String errorCode,
            String errorMessage,
            Instant collectionStartedAt,
            Instant collectedAt,
            Instant processedAt,
            Instant updatedAt,
            long version) {
        return new CrawlRun(
                id,
                jobSourceId,
                generation,
                correlationId,
                status,
                result,
                itemCount,
                adapterVersion,
                processingCursor,
                processingOwner,
                processingLeaseUntil,
                errorCode,
                errorMessage,
                requestedAt,
                collectionStartedAt,
                collectedAt,
                processedAt,
                updatedAt,
                version);
    }

    private void requireStatus(CrawlRunStatus required) {
        if (status != required) {
            throw new IllegalStateException("Expected " + required + " but was " + status);
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
