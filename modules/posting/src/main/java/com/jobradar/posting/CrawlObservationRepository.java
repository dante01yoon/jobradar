package com.jobradar.posting;

import java.time.Instant;

public interface CrawlObservationRepository {

    boolean recordIfAbsent(
            long crawlRunId,
            long jobSourceId,
            long jobPostingSourceId,
            String sourceItemKey,
            long stagingId,
            Instant observedAt);
}
