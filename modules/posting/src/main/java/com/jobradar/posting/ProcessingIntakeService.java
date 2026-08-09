package com.jobradar.posting;

import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.outbox.ProcessedEventRepository;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import com.jobradar.scheduling.CrawlRunStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProcessingIntakeService {

    private static final String CONSUMER_NAME = "processing-worker";

    private final ProcessedEventRepository processedEventRepository;
    private final CrawlRunRepository crawlRunRepository;
    private final JobSourceRepository jobSourceRepository;
    private final Clock clock;
    private final Duration leaseDuration;

    public ProcessingIntakeService(
            ProcessedEventRepository processedEventRepository,
            CrawlRunRepository crawlRunRepository,
            JobSourceRepository jobSourceRepository,
            Clock clock,
            @Value("${jobradar.processor.lease-duration:PT5M}") Duration leaseDuration) {
        this.processedEventRepository = processedEventRepository;
        this.crawlRunRepository = crawlRunRepository;
        this.jobSourceRepository = jobSourceRepository;
        this.clock = clock;
        this.leaseDuration = leaseDuration;
    }

    @Transactional
    public ProcessingIntakeOutcome accept(long crawlRunId, UUID sourceEventId, String owner) {
        Instant now = clock.instant();
        if (!processedEventRepository.recordIfAbsent(CONSUMER_NAME, sourceEventId, now)) {
            return ProcessingIntakeOutcome.ALREADY_HANDLED;
        }
        CrawlRun run = crawlRunRepository.lockById(crawlRunId).orElseThrow();
        JobSource source = jobSourceRepository.lockById(run.jobSourceId()).orElseThrow();
        if (run.generation() <= source.lastAppliedGeneration()) {
            crawlRunRepository.save(run.markStale(now));
            return ProcessingIntakeOutcome.STALE;
        }
        if (run.status() == CrawlRunStatus.PROCESSING
                || run.status() == CrawlRunStatus.PROCESSED
                || run.status() == CrawlRunStatus.STALE) {
            return ProcessingIntakeOutcome.BUSY;
        }
        crawlRunRepository.save(run.startProcessing(owner, now, now.plus(leaseDuration)));
        return ProcessingIntakeOutcome.READY;
    }
}
