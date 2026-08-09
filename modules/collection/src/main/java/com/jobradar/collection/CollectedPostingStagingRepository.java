package com.jobradar.collection;

import java.time.Instant;
import java.util.List;

public interface CollectedPostingStagingRepository {

    void saveBatch(long crawlRunId, List<CollectedPosting> postings, Instant createdAt);

    List<StagedPosting> findUnprocessedPage(long crawlRunId, long afterId, int limit);

    void markProcessed(List<Long> stagingIds, Instant processedAt);

    long countByCrawlRunId(long crawlRunId);
}
