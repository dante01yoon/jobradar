package com.jobradar.scheduling;

import java.time.Instant;
import java.util.Optional;

public interface CrawlRunRepository {

    CrawlRun save(CrawlRun run);

    Optional<CrawlRun> findById(long id);

    Optional<CrawlRun> lockById(long id);

    Optional<CrawlRun> findByJobSourceIdAndGeneration(long jobSourceId, long generation);

    boolean tryStartCollection(long crawlRunId, Instant now, Instant staleBefore);

    boolean releaseCollectionForRetry(long crawlRunId, Instant now);
}
