package com.jobradar.collection;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxRepository;
import com.jobradar.outbox.ProcessedEventRepository;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CollectionFinalizationService {

    private static final String CONSUMER_NAME = "collector-worker";

    private final CrawlRunRepository crawlRunRepository;
    private final CollectedPostingStagingRepository stagingRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxRepository outboxRepository;

    public CollectionFinalizationService(
            CrawlRunRepository crawlRunRepository,
            CollectedPostingStagingRepository stagingRepository,
            ProcessedEventRepository processedEventRepository,
            OutboxRepository outboxRepository) {
        this.crawlRunRepository = crawlRunRepository;
        this.stagingRepository = stagingRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxRepository = outboxRepository;
    }

    @Transactional
    public CollectorOutcome complete(
            long crawlRunId, UUID sourceEventId, CollectionResult result, Instant now) {
        if (!processedEventRepository.recordIfAbsent(CONSUMER_NAME, sourceEventId, now)) {
            return CollectorOutcome.ALREADY_HANDLED;
        }
        CrawlRun run = crawlRunRepository.findById(crawlRunId).orElseThrow();
        stagingRepository.saveBatch(crawlRunId, result.postings(), now);
        CrawlRun completed = crawlRunRepository.save(run.completeCollection(
                result.result(), result.postings().size(), result.adapterVersion(), now));
        EventEnvelope event = new EventEnvelope(
                UUID.randomUUID(),
                "crawl.completed.v1",
                1,
                now,
                completed.correlationId(),
                "CrawlRun",
                completed.id(),
                completed.generation(),
                Map.of(
                        "crawlRunId", completed.id(),
                        "jobSourceId", completed.jobSourceId(),
                        "crawlGeneration", completed.generation(),
                        "result", result.result().name(),
                        "itemCount", result.postings().size(),
                        "adapterVersion", result.adapterVersion()));
        outboxRepository.append(event, now);
        return CollectorOutcome.COMPLETED;
    }

    @Transactional
    public CollectorOutcome fail(
            long crawlRunId,
            UUID sourceEventId,
            String errorCode,
            String errorMessage,
            Instant now) {
        if (!processedEventRepository.recordIfAbsent(CONSUMER_NAME, sourceEventId, now)) {
            return CollectorOutcome.ALREADY_HANDLED;
        }
        CrawlRun run = crawlRunRepository.findById(crawlRunId).orElseThrow();
        CrawlRun failed = crawlRunRepository.save(run.failCollection(errorCode, errorMessage, now));
        EventEnvelope event = new EventEnvelope(
                UUID.randomUUID(),
                "crawl.failed.v1",
                1,
                now,
                failed.correlationId(),
                "CrawlRun",
                failed.id(),
                failed.generation(),
                Map.of(
                        "crawlRunId", failed.id(),
                        "jobSourceId", failed.jobSourceId(),
                        "crawlGeneration", failed.generation(),
                        "errorCode", errorCode));
        outboxRepository.append(event, now);
        return CollectorOutcome.FAILED;
    }
}
