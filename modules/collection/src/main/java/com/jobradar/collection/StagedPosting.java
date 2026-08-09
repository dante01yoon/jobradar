package com.jobradar.collection;

import java.time.Instant;
import java.util.Objects;

public record StagedPosting(
        long id,
        long crawlRunId,
        CollectedPosting posting,
        Instant processedAt,
        Instant createdAt) {

    public StagedPosting {
        if (id < 1 || crawlRunId < 1) {
            throw new IllegalArgumentException("Staging and crawl run ids must be positive");
        }
        Objects.requireNonNull(posting, "posting");
        Objects.requireNonNull(createdAt, "createdAt");
    }
}
