package com.jobradar.collection;

import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CollectorService {

    private final CrawlRunRepository crawlRunRepository;
    private final JobSourceRepository jobSourceRepository;
    private final JobSourceAdapterRegistry adapterRegistry;
    private final CollectionFinalizationService finalizationService;
    private final Clock clock;
    private final Duration staleAfter;

    public CollectorService(
            CrawlRunRepository crawlRunRepository,
            JobSourceRepository jobSourceRepository,
            JobSourceAdapterRegistry adapterRegistry,
            CollectionFinalizationService finalizationService,
            Clock clock,
            @Value("${jobradar.collector.stale-after:PT10M}") Duration staleAfter) {
        this.crawlRunRepository = crawlRunRepository;
        this.jobSourceRepository = jobSourceRepository;
        this.adapterRegistry = adapterRegistry;
        this.finalizationService = finalizationService;
        this.clock = clock;
        this.staleAfter = staleAfter;
    }

    public CollectorOutcome collect(long crawlRunId, UUID sourceEventId) {
        Instant startedAt = clock.instant();
        boolean started = crawlRunRepository.tryStartCollection(
                crawlRunId, startedAt, startedAt.minus(staleAfter));
        if (!started) {
            return CollectorOutcome.ALREADY_HANDLED;
        }

        CrawlRun run = crawlRunRepository.findById(crawlRunId).orElseThrow();
        JobSource source = jobSourceRepository.findById(run.jobSourceId()).orElseThrow();
        CollectionRequest request = new CollectionRequest(
                run.id(),
                source.id(),
                run.generation(),
                run.correlationId(),
                source.configuration());

        try {
            CollectionResult result = adapterRegistry.get(source.sourceType()).collect(request);
            return finalizationService.complete(run.id(), sourceEventId, result, clock.instant());
        } catch (CollectionFailureException failure) {
            if (failure.retryable()) {
                crawlRunRepository.releaseCollectionForRetry(run.id(), clock.instant());
                throw failure;
            }
            return finalizationService.fail(
                    run.id(), sourceEventId, failure.code(), failure.getMessage(), clock.instant());
        } catch (RuntimeException failure) {
            crawlRunRepository.releaseCollectionForRetry(run.id(), clock.instant());
            throw failure;
        }
    }
}
