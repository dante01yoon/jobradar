package com.jobradar.scheduling;

import java.util.Optional;

public interface CrawlRunRepository {

    CrawlRun save(CrawlRun run);

    Optional<CrawlRun> findById(long id);

    Optional<CrawlRun> findByJobSourceIdAndGeneration(long jobSourceId, long generation);
}
