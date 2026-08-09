package com.jobradar.posting;

import com.jobradar.collection.CollectedPostingStagingRepository;
import com.jobradar.collection.StagedPosting;
import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxRepository;
import com.jobradar.scheduling.CrawlResult;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProcessingPageService {

    private final CrawlRunRepository crawlRunRepository;
    private final JobSourceRepository jobSourceRepository;
    private final CollectedPostingStagingRepository stagingRepository;
    private final JobPostingRepository postingRepository;
    private final JobPostingSourceRepository sourceRepository;
    private final CrawlObservationRepository observationRepository;
    private final PostingSnapshotRepository snapshotRepository;
    private final OutboxRepository outboxRepository;
    private final Clock clock;
    private final int pageSize;
    private final Duration leaseDuration;

    public ProcessingPageService(
            CrawlRunRepository crawlRunRepository,
            JobSourceRepository jobSourceRepository,
            CollectedPostingStagingRepository stagingRepository,
            JobPostingRepository postingRepository,
            JobPostingSourceRepository sourceRepository,
            CrawlObservationRepository observationRepository,
            PostingSnapshotRepository snapshotRepository,
            OutboxRepository outboxRepository,
            Clock clock,
            @Value("${jobradar.processor.page-size:200}") int pageSize,
            @Value("${jobradar.processor.lease-duration:PT5M}") Duration leaseDuration) {
        this.crawlRunRepository = crawlRunRepository;
        this.jobSourceRepository = jobSourceRepository;
        this.stagingRepository = stagingRepository;
        this.postingRepository = postingRepository;
        this.sourceRepository = sourceRepository;
        this.observationRepository = observationRepository;
        this.snapshotRepository = snapshotRepository;
        this.outboxRepository = outboxRepository;
        this.clock = clock;
        if (pageSize < 1) {
            throw new IllegalArgumentException("Processor page size must be positive");
        }
        this.pageSize = pageSize;
        this.leaseDuration = leaseDuration;
    }

    @Transactional
    public ProcessingPageOutcome processNextPage(long crawlRunId, String owner) {
        Instant now = clock.instant();
        CrawlRun run = crawlRunRepository.lockById(crawlRunId).orElseThrow();
        JobSource source = jobSourceRepository.lockById(run.jobSourceId()).orElseThrow();
        if (run.generation() <= source.lastAppliedGeneration()) {
            crawlRunRepository.save(run.markStale(now));
            return ProcessingPageOutcome.STALE;
        }
        if (!run.isProcessingOwner(owner, now)) {
            throw new IllegalStateException("Processing lease is not owned by " + owner);
        }

        List<StagedPosting> page = stagingRepository.findUnprocessedPage(
                crawlRunId, run.processingCursor(), pageSize);
        if (page.isEmpty()) {
            finalizeRun(run, source, now);
            return ProcessingPageOutcome.COMPLETE;
        }

        List<Long> processedIds = new ArrayList<>(page.size());
        long cursor = run.processingCursor();
        for (StagedPosting staged : page) {
            applyPosting(run, source, staged, now);
            processedIds.add(staged.id());
            cursor = Math.max(cursor, staged.id());
        }
        stagingRepository.markProcessed(processedIds, now);
        crawlRunRepository.save(
                run.advanceProcessing(owner, cursor, now, now.plus(leaseDuration)));
        return ProcessingPageOutcome.PAGE_PROCESSED;
    }

    private void applyPosting(CrawlRun run, JobSource source, StagedPosting staged, Instant now) {
        NormalizedPosting normalized = PostingNormalizer.normalize(
                source.companyId(), staged.posting());
        Optional<JobPostingSource> exactSource = sourceRepository
                .findByJobSourceIdAndExternalPostingId(
                        source.id(), normalized.externalPostingId())
                .or(() -> sourceRepository.findByJobSourceIdAndSourceItemKey(
                        source.id(), normalized.sourceItemKey()));

        JobPosting posting;
        JobPostingSource postingSource;
        String eventType = null;
        if (exactSource.isPresent()) {
            JobPostingSource existingSource = exactSource.orElseThrow();
            JobPosting existingPosting = postingRepository
                    .findById(existingSource.jobPostingId())
                    .orElseThrow();
            JobPosting updated = existingPosting.updateFrom(normalized, now);
            if (existingPosting.status() == JobPostingStatus.CLOSED) {
                updated = updated.reconcileSourceAvailability(true, now);
                eventType = "posting.reopened.v1";
            } else if (updated.postingVersion() > existingPosting.postingVersion()) {
                eventType = "posting.updated.v1";
            }
            posting = updated.equals(existingPosting)
                    ? existingPosting
                    : postingRepository.save(updated);
            postingSource = sourceRepository.save(
                    existingSource.observe(normalized, run.generation(), now));
        } else {
            Optional<JobPostingSource> sameIdentity = sourceRepository
                    .findByCompanyIdAndIdentityFingerprint(
                            source.companyId(), normalized.identityFingerprint());
            if (sameIdentity.isPresent()) {
                JobPosting existingPosting = postingRepository
                        .findById(sameIdentity.orElseThrow().jobPostingId())
                        .orElseThrow();
                JobPosting updated = existingPosting.updateFrom(normalized, now);
                if (existingPosting.status() == JobPostingStatus.CLOSED) {
                    updated = updated.reconcileSourceAvailability(true, now);
                    eventType = "posting.reopened.v1";
                } else if (updated.postingVersion() > existingPosting.postingVersion()) {
                    eventType = "posting.updated.v1";
                }
                posting = updated.equals(existingPosting)
                        ? existingPosting
                        : postingRepository.save(updated);
            } else {
                posting = postingRepository.save(JobPosting.create(normalized, now));
                eventType = "posting.created.v1";
            }
            postingSource = sourceRepository.save(JobPostingSource.observeNew(
                    posting.id(), source.id(), normalized, run.generation(), now));
        }

        observationRepository.recordIfAbsent(
                run.id(),
                source.id(),
                postingSource.id(),
                normalized.sourceItemKey(),
                staged.id(),
                now);
        if (eventType != null) {
            snapshotRepository.saveIfAbsent(
                    posting.id(),
                    posting.postingVersion(),
                    normalized.contentHash(),
                    snapshot(posting),
                    now);
            appendPostingEvent(eventType, posting, run, now);
        }
    }

    private void finalizeRun(CrawlRun run, JobSource source, Instant now) {
        if (run.result() == CrawlResult.FULL_SUCCESS) {
            Set<Long> affectedPostingIds = new LinkedHashSet<>();
            for (JobPostingSource candidate :
                    sourceRepository.findMissingCandidates(source.id(), run.generation())) {
                JobPostingSource missing = candidate.markMissing(now);
                sourceRepository.save(missing);
                affectedPostingIds.add(missing.jobPostingId());
            }
            for (long postingId : affectedPostingIds) {
                JobPosting posting = postingRepository.findById(postingId).orElseThrow();
                boolean hasValidSource = sourceRepository.findByJobPostingId(postingId).stream()
                        .anyMatch(candidate ->
                                candidate.status() != JobPostingSourceStatus.CLOSED);
                JobPosting reconciled = posting.reconcileSourceAvailability(hasValidSource, now);
                if (!reconciled.equals(posting)) {
                    JobPosting saved = postingRepository.save(reconciled);
                    appendPostingEvent("posting.closed.v1", saved, run, now);
                }
            }
        }
        jobSourceRepository.save(source.applyGeneration(run.generation(), now));
        crawlRunRepository.save(run.completeProcessing(now));
    }

    private void appendPostingEvent(
            String eventType, JobPosting posting, CrawlRun run, Instant now) {
        outboxRepository.append(
                new EventEnvelope(
                        UUID.randomUUID(),
                        eventType,
                        1,
                        now,
                        run.correlationId(),
                        "JobPosting",
                        posting.id(),
                        posting.postingVersion(),
                        Map.of(
                                "postingId", posting.id(),
                                "companyId", posting.companyId(),
                                "postingVersion", posting.postingVersion(),
                                "status", posting.status().name())),
                now);
    }

    private static Map<String, Object> snapshot(JobPosting posting) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("title", posting.title());
        snapshot.put("description", posting.description());
        snapshot.put("location", posting.location());
        snapshot.put("careerMin", posting.careerMin());
        snapshot.put("careerMax", posting.careerMax());
        snapshot.put("employmentType", posting.employmentType());
        snapshot.put("publishedAt", posting.publishedAt());
        snapshot.put("expiresAt", posting.expiresAt());
        snapshot.put("status", posting.status().name());
        return snapshot;
    }
}
