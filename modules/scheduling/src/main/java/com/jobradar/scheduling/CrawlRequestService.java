package com.jobradar.scheduling;

import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CrawlRequestService {

    private final JobSourceRepository sourceRepository;
    private final CrawlRunRepository crawlRunRepository;
    private final OutboxRepository outboxRepository;
    private final Clock clock;
    private final Duration leaseDuration;

    public CrawlRequestService(
            JobSourceRepository sourceRepository,
            CrawlRunRepository crawlRunRepository,
            OutboxRepository outboxRepository,
            Clock clock,
            @Value("${jobradar.scheduler.lease-duration:PT30S}") Duration leaseDuration) {
        this.sourceRepository = sourceRepository;
        this.crawlRunRepository = crawlRunRepository;
        this.outboxRepository = outboxRepository;
        this.clock = clock;
        this.leaseDuration = leaseDuration;
    }

    @Transactional
    public CrawlRun requestNow(long jobSourceId, String requestedBy, UUID correlationId) {
        JobSource source = sourceRepository
                .lockById(jobSourceId)
                .orElseThrow(() -> new JobSourceNotFoundException(jobSourceId));
        return createRequest(source, requestedBy, correlationId, clock.instant());
    }

    @Transactional
    public Optional<CrawlRun> requestNextDue(String schedulerId) {
        Instant now = clock.instant();
        return sourceRepository
                .lockNextDue(now)
                .map(source -> createRequest(source, schedulerId, UUID.randomUUID(), now));
    }

    private CrawlRun createRequest(
            JobSource source, String requestedBy, UUID correlationId, Instant now) {
        JobSource scheduled = source.schedule(requestedBy, now, leaseDuration);
        sourceRepository.save(scheduled);

        CrawlRun run = crawlRunRepository.save(CrawlRun.requested(
                scheduled.id(), scheduled.lastScheduledGeneration(), correlationId, now));
        EventEnvelope event = new EventEnvelope(
                UUID.randomUUID(),
                "crawl.requested.v1",
                1,
                now,
                correlationId,
                "CrawlRun",
                run.id(),
                run.generation(),
                Map.of(
                        "crawlRunId", run.id(),
                        "jobSourceId", run.jobSourceId(),
                        "crawlGeneration", run.generation()));
        outboxRepository.append(event, now);
        return run;
    }
}
