package com.jobradar.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.company.Company;
import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.company.SourceType;
import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxMessage;
import com.jobradar.outbox.OutboxRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CrawlRequestServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Test
    void createsGenerationRunAndOutboxFromOneRequestPath() {
        InMemoryJobSourceRepository sources = new InMemoryJobSourceRepository(persistedSource());
        InMemoryCrawlRunRepository runs = new InMemoryCrawlRunRepository();
        CapturingOutboxRepository outbox = new CapturingOutboxRepository();
        CrawlRequestService service = new CrawlRequestService(
                sources,
                runs,
                outbox,
                (companyId, recentSince) -> CrawlPrioritySignals.empty(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofSeconds(30),
                Duration.ofDays(14));
        UUID correlationId = UUID.randomUUID();

        CrawlRun run = service.requestNow(5L, "admin", correlationId);

        assertThat(run.generation()).isEqualTo(1L);
        assertThat(sources.source.lastScheduledGeneration()).isEqualTo(1L);
        assertThat(sources.source.leaseOwner()).isEqualTo("admin");
        assertThat(runs.saved).containsExactly(run);
        assertThat(outbox.events)
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.eventType()).isEqualTo("crawl.requested.v1");
                    assertThat(event.aggregateId()).isEqualTo(run.id());
                    assertThat(event.aggregateVersion()).isEqualTo(1L);
                    assertThat(event.correlationId()).isEqualTo(correlationId);
                    assertThat(event.payload()).containsEntry("jobSourceId", 5L);
                    assertThat(event.payload()).containsEntry("priority", "LOW");
                });
    }

    private static JobSource persistedSource() {
        Company company = Company.create("OpenAI", NOW);
        return new JobSource(
                5L,
                7L,
                SourceType.FIXTURE,
                "openai-careers",
                Map.of("fixture", "openai.json"),
                true,
                Duration.ofHours(1),
                NOW,
                null,
                null,
                0,
                0,
                0,
                company.createdAt(),
                NOW,
                0);
    }

    private static final class InMemoryJobSourceRepository implements JobSourceRepository {
        private JobSource source;

        private InMemoryJobSourceRepository(JobSource source) {
            this.source = source;
        }

        @Override
        public JobSource save(JobSource source) {
            this.source = source;
            return source;
        }

        @Override
        public Optional<JobSource> findById(long id) {
            return source.id() == id ? Optional.of(source) : Optional.empty();
        }

        @Override
        public Optional<JobSource> lockById(long id) {
            return findById(id);
        }

        @Override
        public Optional<JobSource> lockNextDue(Instant now) {
            return source.isDueAt(now) ? Optional.of(source) : Optional.empty();
        }

        @Override
        public List<JobSource> findAll() {
            return List.of(source);
        }

        @Override
        public List<JobSource> findDueSources(Instant now, int limit) {
            return source.isDueAt(now) ? List.of(source) : List.of();
        }
    }

    private static final class InMemoryCrawlRunRepository implements CrawlRunRepository {
        private final List<CrawlRun> saved = new ArrayList<>();

        @Override
        public CrawlRun save(CrawlRun run) {
            CrawlRun persisted = run.id() == null ? run.withId(saved.size() + 1L) : run;
            saved.add(persisted);
            return persisted;
        }

        @Override
        public Optional<CrawlRun> findById(long id) {
            return saved.stream().filter(run -> run.id() == id).findFirst();
        }

        @Override
        public Optional<CrawlRun> lockById(long id) {
            return findById(id);
        }

        @Override
        public Optional<CrawlRun> findByJobSourceIdAndGeneration(long jobSourceId, long generation) {
            return saved.stream()
                    .filter(run -> run.jobSourceId() == jobSourceId && run.generation() == generation)
                    .findFirst();
        }

        @Override
        public List<CrawlRun> findAll() {
            return List.copyOf(saved);
        }

        @Override
        public boolean tryStartCollection(long crawlRunId, Instant now, Instant staleBefore) {
            return false;
        }

        @Override
        public boolean releaseCollectionForRetry(long crawlRunId, Instant now) {
            return false;
        }
    }

    private static final class CapturingOutboxRepository implements OutboxRepository {
        private final List<EventEnvelope> events = new ArrayList<>();

        @Override
        public OutboxMessage append(EventEnvelope event, Instant availableAt) {
            events.add(event);
            return OutboxMessage.pending(events.size(), event, availableAt);
        }

        @Override
        public Optional<OutboxMessage> findByEventId(UUID eventId) {
            return Optional.empty();
        }

        @Override
        public List<OutboxMessage> claimAvailable(
                Instant now, int limit, String claimant, Duration leaseDuration) {
            return List.of();
        }

        @Override
        public void markPublished(long outboxId, String claimant, Instant publishedAt) {}

        @Override
        public void scheduleRetry(
                long outboxId, String claimant, Instant now, Duration backoff, String error) {}

        @Override
        public long countPending() {
            return events.size();
        }
    }
}
