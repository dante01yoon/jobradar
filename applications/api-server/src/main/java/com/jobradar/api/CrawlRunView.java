package com.jobradar.api;

import com.jobradar.scheduling.CrawlResult;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunStatus;
import java.time.Instant;
import java.util.UUID;

public record CrawlRunView(
        long id,
        long jobSourceId,
        long generation,
        UUID correlationId,
        CrawlRunStatus status,
        CrawlResult result,
        int itemCount,
        long stagingCount,
        String adapterVersion,
        String errorCode,
        String errorMessage,
        Instant requestedAt,
        Instant collectedAt,
        Instant processedAt,
        Instant updatedAt) {

    static CrawlRunView from(CrawlRun run, long stagingCount) {
        return new CrawlRunView(
                run.id(),
                run.jobSourceId(),
                run.generation(),
                run.correlationId(),
                run.status(),
                run.result(),
                run.itemCount(),
                stagingCount,
                run.adapterVersion(),
                run.errorCode(),
                run.errorMessage(),
                run.requestedAt(),
                run.collectedAt(),
                run.processedAt(),
                run.updatedAt());
    }
}
