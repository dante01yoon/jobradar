package com.jobradar.scheduling;

import java.time.Instant;

@FunctionalInterface
public interface CrawlPriorityRepository {

    CrawlPrioritySignals load(long companyId, Instant recentSince);
}
