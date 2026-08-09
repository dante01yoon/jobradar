package com.jobradar.mysql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jobradar.collection.CollectedPosting;
import com.jobradar.collection.CollectedPostingStagingRepository;
import com.jobradar.collection.CollectionFinalizationService;
import com.jobradar.collection.CollectionResult;
import com.jobradar.collection.CollectorOutcome;
import com.jobradar.company.Company;
import com.jobradar.company.CompanyRepository;
import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.company.SourceType;
import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxMessage;
import com.jobradar.outbox.OutboxRepository;
import com.jobradar.outbox.OutboxStatus;
import com.jobradar.outbox.ProcessedEventRepository;
import com.jobradar.scheduling.CrawlRequestService;
import com.jobradar.scheduling.CrawlResult;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import com.jobradar.scheduling.CrawlRunStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        classes = MySqlTestApplication.class,
        properties = {
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "spring.flyway.enabled=true"
        })
class FoundationPersistenceIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4.10")
            .withDatabaseName("jobradar")
            .withUsername("jobradar")
            .withPassword("jobradar-test");

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
    }

    @Autowired
    CompanyRepository companyRepository;

    @Autowired
    JobSourceRepository jobSourceRepository;

    @Autowired
    OutboxRepository outboxRepository;

    @Autowired
    ProcessedEventRepository processedEventRepository;

    @Autowired
    CrawlRunRepository crawlRunRepository;

    @Autowired
    CrawlRequestService crawlRequestService;

    @Autowired
    CollectionFinalizationService collectionFinalizationService;

    @Autowired
    CollectedPostingStagingRepository stagingRepository;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM crawl_observations");
        jdbcTemplate.update("DELETE FROM job_posting_snapshots");
        jdbcTemplate.update("DELETE FROM job_posting_sources");
        jdbcTemplate.update("DELETE FROM job_postings");
        jdbcTemplate.update("DELETE FROM collected_posting_staging");
        jdbcTemplate.update("DELETE FROM processed_events");
        jdbcTemplate.update("DELETE FROM outbox_events");
        jdbcTemplate.update("DELETE FROM crawl_runs");
        jdbcTemplate.update("DELETE FROM job_sources");
        jdbcTemplate.update("DELETE FROM companies");
    }

    @Test
    void flywayCreatesFoundationTables() {
        Integer tableCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN (
                    'companies', 'job_sources', 'crawl_runs', 'collected_posting_staging',
                    'job_postings', 'job_posting_sources', 'crawl_observations',
                    'job_posting_snapshots', 'outbox_events', 'processed_events'
                  )
                """,
                Integer.class);

        assertThat(tableCount).isEqualTo(10);
    }

    @Test
    void persistsCompanyAndJobSource() {
        Company company = companyRepository.save(Company.create("OpenAI " + UUID.randomUUID(), NOW));
        JobSource source = jobSourceRepository.save(JobSource.create(
                company.id(),
                SourceType.FIXTURE,
                "source-" + UUID.randomUUID(),
                Map.of("fixture", "openai.json"),
                Duration.ofHours(1),
                NOW));

        assertThat(companyRepository.findById(company.id())).contains(company);
        assertThat(jobSourceRepository.findById(source.id())).contains(source);
        assertThat(jobSourceRepository.findDueSources(NOW, 10)).contains(source);
    }

    @Test
    void databaseRejectsDuplicateNormalizedCompanyName() {
        String name = "Duplicate " + UUID.randomUUID();
        companyRepository.save(Company.create(name, NOW));

        assertThatThrownBy(() -> companyRepository.save(Company.create(name.toUpperCase(), NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void appendsClaimsAndPublishesOutboxMessage() {
        EventEnvelope event = event(1L, 1L);
        OutboxMessage appended = outboxRepository.append(event, NOW);

        OutboxMessage claimed = outboxRepository
                .claimAvailable(NOW, 10, "relay-1", Duration.ofSeconds(30))
                .stream()
                .filter(message -> message.id() == appended.id())
                .findFirst()
                .orElseThrow();
        outboxRepository.markPublished(claimed.id(), "relay-1", NOW.plusSeconds(1));

        assertThat(outboxRepository.findByEventId(event.eventId()))
                .get()
                .extracting(OutboxMessage::status)
                .isEqualTo(OutboxStatus.PUBLISHED);
    }

    @Test
    void databaseRejectsDuplicateAggregateVersionAndEventType() {
        long aggregateId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        outboxRepository.append(event(aggregateId, 1L), NOW);

        assertThatThrownBy(() -> outboxRepository.append(event(aggregateId, 1L), NOW))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recordsProcessedEventOncePerConsumer() {
        UUID eventId = UUID.randomUUID();

        assertThat(processedEventRepository.recordIfAbsent("collector", eventId, NOW)).isTrue();
        assertThat(processedEventRepository.recordIfAbsent("collector", eventId, NOW.plusSeconds(1)))
                .isFalse();
        assertThat(processedEventRepository.recordIfAbsent("processor", eventId, NOW.plusSeconds(1)))
                .isTrue();
    }

    @Test
    void schedulesSourceRunAndOutboxAtomically() {
        JobSource source = persistedSource("atomic");
        UUID correlationId = UUID.randomUUID();

        CrawlRun run = crawlRequestService.requestNow(source.id(), "admin", correlationId);

        assertThat(jobSourceRepository.findById(source.id()))
                .get()
                .extracting(JobSource::lastScheduledGeneration)
                .isEqualTo(1L);
        assertThat(crawlRunRepository.findByJobSourceIdAndGeneration(source.id(), 1L)).contains(run);
        assertThat(outboxRepository.findByEventId(jdbcTemplate.queryForObject(
                        "SELECT event_id FROM outbox_events WHERE aggregate_id = ? AND event_type = 'crawl.requested.v1'",
                        (resultSet, rowNumber) -> UUID.fromString(resultSet.getString(1)),
                        run.id())))
                .isPresent()
                .get()
                .extracting(message -> message.event().correlationId())
                .isEqualTo(correlationId);
    }

    @Test
    void concurrentSchedulersCreateOneRunForOneDueSource() throws Exception {
        JobSource source = persistedSource("concurrent");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Optional<CrawlRun>> first = executor.submit(() -> {
                start.await();
                return crawlRequestService.requestNextDue("scheduler-1");
            });
            Future<Optional<CrawlRun>> second = executor.submit(() -> {
                start.await();
                return crawlRequestService.requestNextDue("scheduler-2");
            });
            start.countDown();

            assertThat(java.util.stream.Stream.of(first.get(), second.get()).filter(Optional::isPresent))
                    .hasSize(1);
            assertThat(jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM crawl_runs WHERE job_source_id = ?",
                            Long.class,
                            source.id()))
                    .isEqualTo(1L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void outboxFailureRollsBackSourceAndRun() {
        JobSource source = persistedSource("rollback");
        OutboxRepository failingOutbox = new DelegatingOutboxRepository(outboxRepository) {
            @Override
            public OutboxMessage append(EventEnvelope event, Instant availableAt) {
                throw new IllegalStateException("injected outbox failure");
            }
        };
        CrawlRequestService directService = new CrawlRequestService(
                jobSourceRepository,
                crawlRunRepository,
                failingOutbox,
                java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC),
                Duration.ofSeconds(30));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.executeWithoutResult(
                        ignored -> directService.requestNow(source.id(), "admin", UUID.randomUUID())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("injected outbox failure");

        assertThat(jobSourceRepository.findById(source.id()))
                .get()
                .extracting(JobSource::lastScheduledGeneration)
                .isEqualTo(0L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM crawl_runs WHERE job_source_id = ?",
                        Long.class,
                        source.id()))
                    .isZero();
    }

    @Test
    void finalizesCollectionWithDurableStagingAndIdempotentReferenceEvent() {
        JobSource source = persistedSource("collection");
        CrawlRun run = crawlRequestService.requestNow(source.id(), "admin", UUID.randomUUID());
        assertThat(crawlRunRepository.tryStartCollection(
                        run.id(), NOW.plusSeconds(1), NOW.minus(Duration.ofMinutes(10))))
                .isTrue();
        UUID sourceEventId = UUID.randomUUID();
        CollectionResult result = new CollectionResult(
                CrawlResult.FULL_SUCCESS,
                java.util.List.of(
                        posting("external:one", "one"),
                        posting("external:two", "two")),
                "fixture:1.0.0");

        CollectorOutcome first = collectionFinalizationService.complete(
                run.id(), sourceEventId, result, NOW.plusSeconds(2));
        CollectorOutcome duplicate = collectionFinalizationService.complete(
                run.id(), sourceEventId, result, NOW.plusSeconds(3));

        assertThat(first).isEqualTo(CollectorOutcome.COMPLETED);
        assertThat(duplicate).isEqualTo(CollectorOutcome.ALREADY_HANDLED);
        assertThat(stagingRepository.countByCrawlRunId(run.id())).isEqualTo(2);
        assertThat(crawlRunRepository.findById(run.id()))
                .get()
                .satisfies(completed -> {
                    assertThat(completed.status()).isEqualTo(CrawlRunStatus.COLLECTED_FULL);
                    assertThat(completed.itemCount()).isEqualTo(2);
                    assertThat(completed.adapterVersion()).isEqualTo("fixture:1.0.0");
                });

        UUID completedEventId = jdbcTemplate.queryForObject(
                """
                SELECT event_id
                FROM outbox_events
                WHERE aggregate_id = ? AND event_type = 'crawl.completed.v1'
                """,
                (resultSet, rowNumber) -> UUID.fromString(resultSet.getString(1)),
                run.id());
        assertThat(outboxRepository.findByEventId(completedEventId))
                .get()
                .extracting(OutboxMessage::event)
                .satisfies(event -> {
                    assertThat(event.payload())
                            .containsEntry("result", "FULL_SUCCESS")
                            .doesNotContainKeys("postings", "items", "description");
                    assertThat(((Number) event.payload().get("crawlRunId")).longValue())
                            .isEqualTo(run.id());
                    assertThat(event.payload().toString()).hasSizeLessThan(512);
                });
    }

    private static CollectedPosting posting(String sourceItemKey, String slug) {
        return new CollectedPosting(
                sourceItemKey,
                slug,
                "https://example.com/jobs/" + slug,
                "https://example.com/apply/" + slug,
                "Backend Engineer " + slug,
                "Build reliable systems " + slug,
                "Remote",
                "3+ years",
                "FULL_TIME",
                NOW.minus(Duration.ofDays(1)),
                NOW.plus(Duration.ofDays(30)),
                Map.of("source", "integration-test"));
    }

    private JobSource persistedSource(String prefix) {
        Company company = companyRepository.save(Company.create(
                prefix + "-company-" + UUID.randomUUID(), NOW));
        return jobSourceRepository.save(JobSource.create(
                company.id(),
                SourceType.FIXTURE,
                prefix + "-source-" + UUID.randomUUID(),
                Map.of("fixture", "openai.json"),
                Duration.ofHours(1),
                NOW));
    }

    private static EventEnvelope event(long aggregateId, long aggregateVersion) {
        return new EventEnvelope(
                UUID.randomUUID(),
                "crawl.requested.v1",
                1,
                NOW,
                UUID.randomUUID(),
                "CrawlRun",
                aggregateId,
                aggregateVersion,
                Map.of("crawlRunId", aggregateId));
    }

    private static class DelegatingOutboxRepository implements OutboxRepository {
        private final OutboxRepository delegate;

        private DelegatingOutboxRepository(OutboxRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public OutboxMessage append(EventEnvelope event, Instant availableAt) {
            return delegate.append(event, availableAt);
        }

        @Override
        public Optional<OutboxMessage> findByEventId(UUID eventId) {
            return delegate.findByEventId(eventId);
        }

        @Override
        public java.util.List<OutboxMessage> claimAvailable(
                Instant now, int limit, String claimant, Duration leaseDuration) {
            return delegate.claimAvailable(now, limit, claimant, leaseDuration);
        }

        @Override
        public void markPublished(long outboxId, String claimant, Instant publishedAt) {
            delegate.markPublished(outboxId, claimant, publishedAt);
        }

        @Override
        public void scheduleRetry(
                long outboxId, String claimant, Instant now, Duration backoff, String error) {
            delegate.scheduleRetry(outboxId, claimant, now, backoff, error);
        }

        @Override
        public long countPending() {
            return delegate.countPending();
        }
    }
}
