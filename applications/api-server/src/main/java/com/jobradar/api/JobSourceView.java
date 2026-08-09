package com.jobradar.api;

import com.jobradar.company.JobSource;
import com.jobradar.company.SourceType;
import java.time.Instant;
import java.util.Map;

public record JobSourceView(
        long id,
        long companyId,
        SourceType sourceType,
        String externalCompanyKey,
        Map<String, Object> configuration,
        boolean enabled,
        long crawlIntervalSeconds,
        Instant nextCrawlAt,
        long lastScheduledGeneration,
        long lastAppliedGeneration,
        int consecutiveFailures) {

    static JobSourceView from(JobSource source) {
        return new JobSourceView(
                source.id(),
                source.companyId(),
                source.sourceType(),
                source.externalCompanyKey(),
                source.configuration(),
                source.enabled(),
                source.crawlInterval().toSeconds(),
                source.nextCrawlAt(),
                source.lastScheduledGeneration(),
                source.lastAppliedGeneration(),
                source.consecutiveFailures());
    }
}
