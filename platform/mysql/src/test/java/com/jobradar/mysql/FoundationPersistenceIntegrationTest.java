package com.jobradar.mysql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jobradar.analytics.AnalyticsProjectionService;
import com.jobradar.analytics.AnalyticsQueryService;
import com.jobradar.analytics.DailyAnalyticsSnapshotService;
import com.jobradar.collection.CollectedPosting;
import com.jobradar.collection.CollectedPostingStagingRepository;
import com.jobradar.collection.CollectionFinalizationService;
import com.jobradar.collection.CollectionResult;
import com.jobradar.collection.CollectorOutcome;
import com.jobradar.deadletter.DeadLetterEvent;
import com.jobradar.deadletter.DeadLetterRepository;
import com.jobradar.deadletter.DeadLetterStatus;
import com.jobradar.company.Company;
import com.jobradar.company.CompanyRepository;
import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.company.SourceType;
import com.jobradar.identity.AuthenticationTokens;
import com.jobradar.identity.IdentityService;
import com.jobradar.identity.InvalidVerificationTokenException;
import com.jobradar.identity.RefreshTokenReuseDetectedException;
import com.jobradar.identity.SecretCipher;
import com.jobradar.identity.SecretValue;
import com.jobradar.identity.UserStatus;
import com.jobradar.identity.VerificationRateLimitedException;
import com.jobradar.notification.NotificationCadence;
import com.jobradar.notification.DeliveryAttemptResult;
import com.jobradar.notification.DeliveryPreparationService;
import com.jobradar.notification.DeliveryResultService;
import com.jobradar.notification.NotificationChannelService;
import com.jobradar.notification.NotificationDeliveryStatus;
import com.jobradar.notification.NotificationDeliveryRepository;
import com.jobradar.notification.NotificationDigestRepository;
import com.jobradar.notification.NotificationInboxService;
import com.jobradar.notification.NotificationPlannerService;
import com.jobradar.identity.UserAccount;
import com.jobradar.identity.UserAccountRepository;
import com.jobradar.identity.UserRole;
import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxMessage;
import com.jobradar.outbox.OutboxRepository;
import com.jobradar.outbox.OutboxStatus;
import com.jobradar.outbox.ProcessedEventRepository;
import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingRepository;
import com.jobradar.posting.JobPostingSource;
import com.jobradar.posting.JobPostingSourceRepository;
import com.jobradar.posting.JobPostingSourceStatus;
import com.jobradar.posting.JobPostingStatus;
import com.jobradar.posting.NormalizedPosting;
import com.jobradar.posting.ProcessingIntakeOutcome;
import com.jobradar.posting.ProcessingService;
import com.jobradar.scheduling.CrawlRequestService;
import com.jobradar.scheduling.CrawlPriorityRepository;
import com.jobradar.scheduling.CrawlResult;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import com.jobradar.scheduling.CrawlRunStatus;
import com.jobradar.search.SearchReindexStateRepository;
import com.jobradar.subscription.PostingCandidate;
import com.jobradar.subscription.WatchSubscription;
import com.jobradar.subscription.WatchSubscriptionService;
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
            "spring.flyway.enabled=true",
            "jobradar.identity.enabled=true",
            "jobradar.identity.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "jobradar.identity.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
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
    CrawlPriorityRepository crawlPriorityRepository;

    @Autowired
    CollectionFinalizationService collectionFinalizationService;

    @Autowired
    CollectedPostingStagingRepository stagingRepository;

    @Autowired
    ProcessingService processingService;

    @Autowired
    JobPostingRepository postingRepository;

    @Autowired
    JobPostingSourceRepository postingSourceRepository;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    IdentityService identityService;

    @Autowired
    SecretCipher secretCipher;

    @Autowired
    UserAccountRepository userAccountRepository;

    @Autowired
    WatchSubscriptionService watchSubscriptionService;

    @Autowired
    NotificationPlannerService notificationPlannerService;

    @Autowired
    NotificationInboxService notificationInboxService;

    @Autowired
    NotificationChannelService notificationChannelService;

    @Autowired
    DeliveryPreparationService deliveryPreparationService;

    @Autowired
    DeliveryResultService deliveryResultService;

    @Autowired
    NotificationDeliveryRepository notificationDeliveryRepository;

    @Autowired
    NotificationDigestRepository notificationDigestRepository;

    @Autowired
    AnalyticsProjectionService analyticsProjectionService;

    @Autowired
    AnalyticsQueryService analyticsQueryService;

    @Autowired
    DailyAnalyticsSnapshotService dailyAnalyticsSnapshotService;

    @Autowired
    DeadLetterRepository deadLetterRepository;

    @Autowired
    SearchReindexStateRepository searchReindexStateRepository;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update(
                """
                UPDATE search_reindex_state
                SET status = 'IDLE', target_index = NULL, started_at = NULL,
                    completed_at = NULL, version = 0
                WHERE id = 1
                """);
        jdbcTemplate.update("DELETE FROM dead_letter_events");
        jdbcTemplate.update("DELETE FROM notification_digest_batches");
        jdbcTemplate.update("DELETE FROM daily_skill_stats");
        jdbcTemplate.update("DELETE FROM analytics_posting_events");
        jdbcTemplate.update("DELETE FROM posting_skills");
        jdbcTemplate.update("DELETE FROM analytics_posting_state");
        jdbcTemplate.update("DELETE FROM skills");
        jdbcTemplate.update("DELETE FROM notification_delivery_items");
        jdbcTemplate.update("DELETE FROM notification_deliveries");
        jdbcTemplate.update("DELETE FROM notification_channels");
        jdbcTemplate.update("DELETE FROM user_job_alerts");
        jdbcTemplate.update("DELETE FROM notification_schedules");
        jdbcTemplate.update("DELETE FROM refresh_tokens");
        jdbcTemplate.update("DELETE FROM email_verifications");
        jdbcTemplate.update("DELETE FROM watch_subscriptions");
        jdbcTemplate.update("DELETE FROM users");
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
    void deadLetterRecordingAndReplayClaimsAreIdempotentAndLeased() {
        UUID eventId = UUID.randomUUID();
        DeadLetterEvent proposed = new DeadLetterEvent(
                null,
                "posting.created.v1",
                1,
                99,
                "jobradar-analytics",
                eventId,
                "42",
                "{\"eventId\":\"" + eventId + "\"}",
                IllegalStateException.class.getName(),
                "projection failed",
                4,
                DeadLetterStatus.PENDING,
                null,
                NOW,
                null,
                0);

        DeadLetterEvent first = deadLetterRepository.recordIfAbsent(proposed);
        DeadLetterEvent duplicate = deadLetterRepository.recordIfAbsent(proposed);
        DeadLetterEvent claimed = deadLetterRepository
                .claimForReplay(first.id(), NOW, Duration.ofMinutes(2))
                .orElseThrow();

        assertThat(duplicate.id()).isEqualTo(first.id());
        assertThat(claimed.status()).isEqualTo(DeadLetterStatus.REPLAYING);
        assertThat(deadLetterRepository.claimForReplay(
                        first.id(), NOW.plus(Duration.ofMinutes(1)), Duration.ofMinutes(2)))
                .isEmpty();
        assertThat(deadLetterRepository.claimForReplay(
                        first.id(), NOW.plus(Duration.ofMinutes(3)), Duration.ofMinutes(2)))
                .isPresent();

        deadLetterRepository.markReplayed(first.id(), NOW.plus(Duration.ofMinutes(4)));
        assertThat(deadLetterRepository.findAll(10))
                .singleElement()
                .satisfies(deadLetter -> {
                    assertThat(deadLetter.status()).isEqualTo(DeadLetterStatus.REPLAYED);
                    assertThat(deadLetter.eventId()).isEqualTo(eventId);
                });
        assertThat(deadLetterRepository.claimForReplay(
                        first.id(), NOW.plus(Duration.ofMinutes(10)), Duration.ofMinutes(2)))
                .isEmpty();
    }

    @Test
    void searchReindexStateResumesOneActiveTargetUntilCompletion() {
        String first = searchReindexStateRepository.beginOrResume(
                "jobradar-postings-100", NOW);
        String resumed = searchReindexStateRepository.beginOrResume(
                "jobradar-postings-200", NOW.plusSeconds(1));

        assertThat(first).isEqualTo("jobradar-postings-100");
        assertThat(resumed).isEqualTo(first);
        assertThat(searchReindexStateRepository.activeTarget()).contains(first);

        searchReindexStateRepository.complete(first, NOW.plusSeconds(2));
        assertThat(searchReindexStateRepository.activeTarget()).isEmpty();
    }

    @Test
    void recentPostingSignalsChangeTheNextCrawlInterval() {
        Company activeCompany = companyRepository.save(
                Company.create("Priority active " + UUID.randomUUID(), NOW));
        Company quietCompany = companyRepository.save(
                Company.create("Priority quiet " + UUID.randomUUID(), NOW));
        JobSource activeSource = jobSourceRepository.save(JobSource.create(
                activeCompany.id(),
                SourceType.FIXTURE,
                "priority-active-" + UUID.randomUUID(),
                Map.of("fixture", "fixtures/openai-jobs.json"),
                Duration.ofHours(1),
                NOW));
        JobSource quietSource = jobSourceRepository.save(JobSource.create(
                quietCompany.id(),
                SourceType.FIXTURE,
                "priority-quiet-" + UUID.randomUUID(),
                Map.of("fixture", "fixtures/openai-jobs.json"),
                Duration.ofHours(1),
                NOW));
        postingRepository.save(JobPosting.create(new NormalizedPosting(
                activeCompany.id(),
                "priority-posting",
                "priority-source",
                "https://example.com/jobs/priority",
                "Backend Engineer",
                "Build distributed systems",
                "Remote",
                2,
                5,
                "2+ years",
                "FULL_TIME",
                NOW,
                null,
                "5".repeat(64),
                "6".repeat(64)), NOW));

        assertThat(crawlPriorityRepository.load(activeCompany.id(), NOW.minus(Duration.ofDays(14))))
                .satisfies(signals -> {
                    assertThat(signals.recentPostings()).isEqualTo(1);
                    assertThat(signals.maximumRecentPostings()).isEqualTo(1);
                });

        crawlRequestService.requestNow(activeSource.id(), "scheduler", UUID.randomUUID());
        crawlRequestService.requestNow(quietSource.id(), "scheduler", UUID.randomUUID());

        assertThat(jobSourceRepository.findById(activeSource.id()).orElseThrow().crawlInterval())
                .isBetween(Duration.ofMinutes(54), Duration.ofMinutes(66));
        assertThat(jobSourceRepository.findById(quietSource.id()).orElseThrow().crawlInterval())
                .isBetween(Duration.ofMinutes(324), Duration.ofMinutes(396));
    }

    @Test
    void postingCursorPageAdvancesWithoutLoadingTheWholeTable() {
        Company company = companyRepository.save(
                Company.create("Paging " + UUID.randomUUID(), NOW));
        JobPosting first = postingRepository.save(JobPosting.create(new NormalizedPosting(
                company.id(),
                "page-1",
                "page-source-1",
                "https://example.com/jobs/page-1",
                "Backend Engineer 1",
                "Build systems",
                "Remote",
                1,
                3,
                "1+ years",
                "FULL_TIME",
                NOW,
                null,
                "1".repeat(64),
                "2".repeat(64)), NOW));
        JobPosting second = postingRepository.save(JobPosting.create(new NormalizedPosting(
                company.id(),
                "page-2",
                "page-source-2",
                "https://example.com/jobs/page-2",
                "Backend Engineer 2",
                "Build reliable systems",
                "Remote",
                2,
                4,
                "2+ years",
                "FULL_TIME",
                NOW,
                null,
                "3".repeat(64),
                "4".repeat(64)), NOW));

        assertThat(postingRepository.findPageAfterId(0, 1))
                .extracting(JobPosting::id)
                .containsExactly(first.id());
        assertThat(postingRepository.findPageAfterId(first.id(), 1))
                .extracting(JobPosting::id)
                .containsExactly(second.id());
        assertThat(postingRepository.findPageAfterId(second.id(), 1)).isEmpty();
    }

    @Test
    void bootstrapAdminIsActiveIdempotentAndCanLogin() {
        String email = "bootstrap-" + UUID.randomUUID() + "@example.com";
        String password = "bootstrap password value";

        assertThat(identityService.bootstrapAdmin(email, password)).isTrue();
        assertThat(identityService.bootstrapAdmin(email, password)).isFalse();

        UserAccount admin = userAccountRepository
                .findByNormalizedEmail(email)
                .orElseThrow();
        assertThat(admin.role()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(identityService.login(email, password).accessToken().value()).isNotBlank();
    }

    @Test
    void analyticsProjectionIsIdempotentVersionOrderedAndQueryable() {
        Company company = companyRepository.save(
                Company.create("Analytics " + UUID.randomUUID(), NOW));
        JobPosting original = postingRepository.save(JobPosting.create(new NormalizedPosting(
                company.id(),
                "analytics-external",
                "analytics-source",
                "https://example.com/jobs/analytics",
                "Java Backend Engineer",
                "Build Kafka and Redis services",
                "Seoul",
                3,
                7,
                "3+ years",
                "FULL_TIME",
                NOW,
                null,
                "1".repeat(64),
                "2".repeat(64)), NOW));
        EventEnvelope created = postingEvent("posting.created.v1", original, UUID.randomUUID());

        assertThat(analyticsProjectionService.project(created).currentStateChanged()).isTrue();
        assertThat(analyticsProjectionService.project(created).duplicateEvent()).isTrue();
        assertThat(analyticsQueryService.topSkills(10))
                .extracting(com.jobradar.analytics.SkillCount::skill)
                .containsExactly("Java", "Kafka", "Redis");

        JobPosting updated = postingRepository.save(original.updateFrom(new NormalizedPosting(
                company.id(),
                "analytics-external",
                "analytics-source",
                "https://example.com/jobs/analytics",
                "Python Platform Engineer",
                "Operate Kubernetes platforms",
                "New York",
                8,
                12,
                "8+ years",
                "FULL_TIME",
                NOW,
                null,
                "3".repeat(64),
                "4".repeat(64)), NOW.plusSeconds(60)));
        analyticsProjectionService.project(postingEvent(
                "posting.updated.v1", updated, UUID.randomUUID()));
        var stale = analyticsProjectionService.project(new EventEnvelope(
                UUID.randomUUID(),
                "posting.updated.v1",
                1,
                NOW.minusSeconds(30),
                UUID.randomUUID(),
                "JobPosting",
                updated.id(),
                1,
                Map.of("postingId", updated.id(), "postingVersion", 1)));
        assertThat(stale.duplicateEvent()).isFalse();
        assertThat(stale.currentStateChanged()).isFalse();

        assertThat(analyticsQueryService.topSkills(10))
                .extracting(com.jobradar.analytics.SkillCount::skill)
                .containsExactly("Kubernetes", "Python");
        assertThat(analyticsQueryService.regions(10))
                .singleElement()
                .satisfies(region -> {
                    assertThat(region.region()).isEqualTo("New York");
                    assertThat(region.count()).isEqualTo(1);
                });
        assertThat(analyticsQueryService.careerLevels())
                .singleElement()
                .satisfies(level -> assertThat(level.level()).isEqualTo("SENIOR"));

        JobPosting closed = postingRepository.save(
                updated.reconcileSourceAvailability(false, NOW.plusSeconds(120)));
        analyticsProjectionService.project(postingEvent(
                "posting.closed.v1", closed, UUID.randomUUID()));
        JobPosting reopened = postingRepository.save(
                closed.reconcileSourceAvailability(true, NOW.plusSeconds(180)));
        analyticsProjectionService.project(postingEvent(
                "posting.reopened.v1", reopened, UUID.randomUUID()));

        assertThat(analyticsQueryService.companyTrend(company.id(), 30))
                .singleElement()
                .satisfies(point -> {
                    assertThat(point.created()).isEqualTo(1);
                    assertThat(point.closed()).isEqualTo(1);
                    assertThat(point.reopened()).isEqualTo(1);
                });
        dailyAnalyticsSnapshotService.refresh();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM daily_skill_stats", Long.class))
                .isEqualTo(2L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT posting_version FROM analytics_posting_state WHERE job_posting_id = ?",
                        Long.class,
                        original.id()))
                .isEqualTo(4L);
    }

    @Test
    void notificationPlannerCreatesInboxAlertExactlyOnceAndRequestsImmediateDelivery() {
        Company company = companyRepository.save(
                Company.create("Alert " + UUID.randomUUID(), NOW));
        UserAccount user = userAccountRepository.save(UserAccount.signup(
                        "alert-" + UUID.randomUUID() + "@example.com",
                        "$2a$test",
                        UserRole.USER,
                        NOW)
                .verifyEmail(NOW));
        watchSubscriptionService.create(
                user.id(),
                company.id(),
                "Seoul",
                2,
                5,
                java.util.Set.of("Backend"),
                java.util.Set.of("Kafka"));
        notificationInboxService.changeSchedule(user.id(), NotificationCadence.IMMEDIATE);
        notificationChannelService.registerEmail(user.id());
        JobPosting posting = postingRepository.save(JobPosting.create(new NormalizedPosting(
                company.id(),
                "external-alert",
                "source-alert",
                "https://example.com/jobs/alert",
                "Backend Engineer",
                "Build Kafka platforms",
                "Seoul",
                3,
                7,
                "3+ years",
                "FULL_TIME",
                NOW,
                NOW.plus(Duration.ofDays(30)),
                "a".repeat(64),
                "b".repeat(64)), NOW));
        EventEnvelope event = postingEvent("posting.created.v1", posting, UUID.randomUUID());

        var first = notificationPlannerService.plan(event);
        var duplicate = notificationPlannerService.plan(event);

        assertThat(first.duplicateEvent()).isFalse();
        assertThat(first.alertsCreated()).isEqualTo(1);
        assertThat(duplicate.duplicateEvent()).isTrue();
        assertThat(notificationInboxService.alerts(user.id()))
                .singleElement()
                .satisfies(alert -> {
                    assertThat(alert.sourceEventId()).isEqualTo(event.eventId());
                    assertThat(alert.readAt()).isNull();
                });
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM user_job_alerts", Long.class))
                .isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM outbox_events WHERE event_type = 'notification.requested.v1'",
                        Long.class))
                .isEqualTo(1L);
        UUID requestedEventId = jdbcTemplate.queryForObject(
                "SELECT event_id FROM outbox_events WHERE event_type = 'notification.requested.v1'",
                (resultSet, rowNumber) -> UUID.fromString(resultSet.getString(1)));
        EventEnvelope requested = outboxRepository.findByEventId(requestedEventId).orElseThrow().event();
        var prepared = deliveryPreparationService.prepare(requested);
        var duplicatePreparation = deliveryPreparationService.prepare(requested);

        assertThat(prepared).singleElement();
        assertThat(duplicatePreparation).isEmpty();
        assertThat(deliveryResultService.record(
                                prepared.getFirst().id(),
                                DeliveryAttemptResult.unknown("PROVIDER_TIMEOUT"))
                        .status())
                .isEqualTo(NotificationDeliveryStatus.UNKNOWN);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM notification_delivery_items", Long.class))
                .isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT encrypted_destination FROM notification_channels", String.class))
                .doesNotContain(user.email());
    }

    @Test
    void notificationRetriesUseExpiringDatabaseClaims() {
        Company company = companyRepository.save(
                Company.create("Retry " + UUID.randomUUID(), NOW));
        UserAccount user = userAccountRepository.save(UserAccount.signup(
                        "retry-" + UUID.randomUUID() + "@example.com",
                        "$2a$test",
                        UserRole.USER,
                        NOW)
                .verifyEmail(NOW));
        watchSubscriptionService.create(
                user.id(), company.id(), null, null, null, java.util.Set.of(), java.util.Set.of());
        notificationInboxService.changeSchedule(user.id(), NotificationCadence.IMMEDIATE);
        notificationChannelService.registerEmail(user.id());
        JobPosting posting = postingRepository.save(JobPosting.create(new NormalizedPosting(
                company.id(),
                "external-retry",
                "source-retry",
                "https://example.com/jobs/retry",
                "Retry Engineer",
                "Build reliable delivery",
                "Remote",
                null,
                null,
                null,
                "FULL_TIME",
                NOW,
                null,
                "e".repeat(64),
                "f".repeat(64)), NOW));
        notificationPlannerService.plan(
                postingEvent("posting.created.v1", posting, UUID.randomUUID()));
        UUID requestedEventId = jdbcTemplate.queryForObject(
                "SELECT event_id FROM outbox_events WHERE event_type = 'notification.requested.v1'",
                (resultSet, rowNumber) -> UUID.fromString(resultSet.getString(1)));
        var delivery = deliveryPreparationService
                .prepare(outboxRepository.findByEventId(requestedEventId).orElseThrow().event())
                .getFirst();
        deliveryResultService.record(
                delivery.id(),
                DeliveryAttemptResult.retryable("SMTP_TEMPORARY", Duration.ofMinutes(1)));
        Map<String, Object> retryRow = jdbcTemplate.queryForMap(
                """
                SELECT status, next_retry_at, claim_token, claim_until
                FROM notification_deliveries WHERE id = ?
                """,
                delivery.id());
        assertThat(retryRow.get("status")).isEqualTo("RETRY_WAIT");
        assertThat(((java.time.LocalDateTime) retryRow.get("next_retry_at"))
                        .toInstant(java.time.ZoneOffset.UTC))
                .isEqualTo(NOW.plus(Duration.ofMinutes(1)));

        UUID firstClaim = UUID.randomUUID();
        assertThat(notificationDeliveryRepository.claimDue(
                        NOW.plus(Duration.ofMinutes(2)),
                        10,
                        Duration.ofMinutes(2),
                        firstClaim))
                .singleElement()
                .satisfies(claimed -> {
                    assertThat(claimed.claimToken()).isEqualTo(firstClaim);
                    assertThat(claimed.claimUntil())
                            .isEqualTo(NOW.plus(Duration.ofMinutes(4)));
                });
        assertThat(notificationDeliveryRepository.claimDue(
                        NOW.plus(Duration.ofMinutes(3)),
                        10,
                        Duration.ofMinutes(2),
                        UUID.randomUUID()))
                .isEmpty();
        assertThat(notificationDeliveryRepository.claimDue(
                        NOW.plus(Duration.ofMinutes(5)),
                        10,
                        Duration.ofMinutes(2),
                        UUID.randomUUID()))
                .singleElement();
    }

    @Test
    void hourlyAndDailyDigestsGroupUndeliveredAlertsOncePerChannelAndWindow() {
        Company company = companyRepository.save(
                Company.create("Digest " + UUID.randomUUID(), NOW));
        UserAccount user = userAccountRepository.save(UserAccount.signup(
                        "digest-" + UUID.randomUUID() + "@example.com",
                        "$2a$test",
                        UserRole.USER,
                        NOW)
                .verifyEmail(NOW));
        watchSubscriptionService.create(
                user.id(), company.id(), null, null, null, java.util.Set.of(), java.util.Set.of());
        notificationInboxService.changeSchedule(user.id(), NotificationCadence.HOURLY);
        notificationChannelService.registerEmail(user.id());
        UserAccount dailyUser = userAccountRepository.save(UserAccount.signup(
                        "daily-digest-" + UUID.randomUUID() + "@example.com",
                        "$2a$test",
                        UserRole.USER,
                        NOW)
                .verifyEmail(NOW));
        watchSubscriptionService.create(
                dailyUser.id(),
                company.id(),
                null,
                null,
                null,
                java.util.Set.of(),
                java.util.Set.of());
        notificationInboxService.changeSchedule(dailyUser.id(), NotificationCadence.DAILY);
        notificationChannelService.registerEmail(dailyUser.id());
        JobPosting posting = postingRepository.save(JobPosting.create(new NormalizedPosting(
                company.id(),
                "external-digest",
                "source-digest",
                "https://example.com/jobs/digest",
                "Digest Engineer",
                "Build grouped notifications",
                "Remote",
                null,
                null,
                null,
                "FULL_TIME",
                NOW,
                null,
                "7".repeat(64),
                "8".repeat(64)), NOW));
        notificationPlannerService.plan(
                postingEvent("posting.created.v1", posting, UUID.randomUUID()));
        notificationPlannerService.plan(
                postingEvent("posting.reopened.v1", posting, UUID.randomUUID()));

        var prepared = notificationDigestRepository.createDue(
                NOW.plus(Duration.ofHours(1)), 10, 100);
        var duplicateWindow = notificationDigestRepository.createDue(
                NOW.plus(Duration.ofHours(1)), 10, 100);
        var dailyPrepared = notificationDigestRepository.createDue(
                NOW.plus(Duration.ofDays(1)), 10, 100);
        var duplicateDailyWindow = notificationDigestRepository.createDue(
                NOW.plus(Duration.ofDays(1)), 10, 100);

        assertThat(prepared)
                .singleElement()
                .satisfies(delivery -> assertThat(
                                notificationDeliveryRepository.findAlertIdsByDeliveryId(delivery.id()))
                        .hasSize(2));
        assertThat(duplicateWindow).isEmpty();
        assertThat(dailyPrepared)
                .singleElement()
                .satisfies(delivery -> assertThat(
                                notificationDeliveryRepository.findAlertIdsByDeliveryId(delivery.id()))
                        .hasSize(2));
        assertThat(duplicateDailyWindow).isEmpty();
        UUID digestClaim = UUID.randomUUID();
        assertThat(notificationDeliveryRepository.claimForAttempt(
                        prepared.getFirst().id(),
                        NOW.plus(Duration.ofHours(1)),
                        Duration.ofMinutes(2),
                        digestClaim))
                .get()
                .extracting(com.jobradar.notification.NotificationDelivery::claimToken)
                .isEqualTo(digestClaim);
        assertThat(notificationDeliveryRepository.claimForAttempt(
                        prepared.getFirst().id(),
                        NOW.plus(Duration.ofHours(1)),
                        Duration.ofMinutes(2),
                        UUID.randomUUID()))
                .isEmpty();
        deliveryResultService.record(
                prepared.getFirst().id(), DeliveryAttemptResult.sent("smtp-message-id"));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM notification_digest_batches", Long.class))
                .isEqualTo(2L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM notification_deliveries", Long.class))
                .isEqualTo(2L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM notification_delivery_items", Long.class))
                .isEqualTo(4L);
        assertThat(jdbcTemplate.queryForList(
                        "SELECT status FROM notification_digest_batches ORDER BY id",
                        String.class))
                .containsExactly("SENT", "PREPARED");
    }

    @Test
    void separateClosedReopenedAndClosedEventsProduceSeparateAlerts() {
        Company company = companyRepository.save(
                Company.create("Lifecycle " + UUID.randomUUID(), NOW));
        UserAccount user = userAccountRepository.save(UserAccount.signup(
                        "lifecycle-" + UUID.randomUUID() + "@example.com",
                        "$2a$test",
                        UserRole.USER,
                        NOW)
                .verifyEmail(NOW));
        watchSubscriptionService.create(
                user.id(), company.id(), null, null, null, java.util.Set.of(), java.util.Set.of());
        JobPosting posting = postingRepository.save(JobPosting.create(new NormalizedPosting(
                company.id(),
                "external-lifecycle",
                "source-lifecycle",
                "https://example.com/jobs/lifecycle",
                "Platform Engineer",
                "Build systems",
                "Remote",
                null,
                null,
                null,
                "FULL_TIME",
                NOW,
                null,
                "c".repeat(64),
                "d".repeat(64)), NOW));

        notificationPlannerService.plan(postingEvent("posting.closed.v1", posting, UUID.randomUUID()));
        notificationPlannerService.plan(postingEvent("posting.reopened.v1", posting, UUID.randomUUID()));
        notificationPlannerService.plan(postingEvent("posting.closed.v1", posting, UUID.randomUUID()));

        assertThat(notificationInboxService.alerts(user.id()))
                .extracting(com.jobradar.notification.UserJobAlert::eventType)
                .containsExactlyInAnyOrder(
                        "posting.closed.v1", "posting.reopened.v1", "posting.closed.v1");
    }

    @Test
    void persistsWatchCriteriaAndMatchesPostingCandidates() {
        Company company = companyRepository.save(
                Company.create("Watch " + UUID.randomUUID(), NOW));
        UserAccount user = userAccountRepository.save(UserAccount.signup(
                        "watch-" + UUID.randomUUID() + "@example.com",
                        "$2a$test",
                        UserRole.USER,
                        NOW)
                .verifyEmail(NOW));

        WatchSubscription created = watchSubscriptionService.create(
                user.id(),
                company.id(),
                "Seoul",
                2,
                5,
                java.util.Set.of("Backend"),
                java.util.Set.of("Kafka"));
        WatchSubscription updated = watchSubscriptionService.replaceSkills(
                user.id(), created.id(), java.util.Set.of("Java", "Kafka"));

        assertThat(watchSubscriptionService.findAll(user.id()))
                .singleElement()
                .isEqualTo(updated);
        assertThat(updated.matches(new PostingCandidate(
                        company.id(),
                        "Backend Engineer",
                        "Java event platform",
                        "Seoul",
                        3,
                        7)))
                .isTrue();
        assertThat(jdbcTemplate.queryForList(
                        "SELECT skill_name FROM watch_skills ORDER BY skill_name", String.class))
                .containsExactly("java", "kafka");
    }

    @Test
    void flywayCreatesIdentityTables() {
        Integer tableCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN ('users', 'email_verifications', 'refresh_tokens')
                """,
                Integer.class);

        assertThat(tableCount).isEqualTo(3);
    }

    @Test
    void signupVerificationLoginAndRefreshReuseRevocationAreAtomic() {
        String email = "security-" + UUID.randomUUID() + "@example.com";
        identityService.signup(email, "correct horse battery");
        SecretValue verificationToken = latestVerificationToken();

        assertThat(jdbcTemplate.queryForObject(
                        "SELECT token_hash FROM email_verifications ORDER BY id DESC LIMIT 1",
                        String.class))
                .doesNotContain(verificationToken.value());
        assertThat(latestVerificationEvent().payload().toString())
                .doesNotContain(verificationToken.value())
                .contains("encryptedToken");

        assertThat(identityService.verifyEmail(verificationToken.value()).status())
                .isEqualTo(UserStatus.ACTIVE);
        assertThatThrownBy(() -> identityService.verifyEmail(verificationToken.value()))
                .isInstanceOf(InvalidVerificationTokenException.class);

        AuthenticationTokens original = identityService.login(email, "correct horse battery");
        AuthenticationTokens rotated = identityService.refresh(original.refreshToken().value());

        assertThat(rotated.refreshTokenFamilyId()).isEqualTo(original.refreshTokenFamilyId());
        assertThat(rotated.refreshToken()).isNotEqualTo(original.refreshToken());
        assertThatThrownBy(() -> identityService.refresh(original.refreshToken().value()))
                .isInstanceOf(RefreshTokenReuseDetectedException.class);
        assertThat(jdbcTemplate.queryForList(
                        "SELECT status FROM refresh_tokens ORDER BY id", String.class))
                .containsExactly("REUSE_DETECTED", "REVOKED");
        assertThatThrownBy(() -> identityService.refresh(rotated.refreshToken().value()))
                .isInstanceOf(com.jobradar.identity.InvalidRefreshTokenException.class);
    }

    @Test
    void concurrentVerificationAllowsExactlyOneUse() throws Exception {
        identityService.signup(
                "once-" + UUID.randomUUID() + "@example.com", "correct horse battery");
        String token = latestVerificationToken().value();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = executor.submit(() -> verifyAfter(start, token));
            Future<Boolean> second = executor.submit(() -> verifyAfter(start, token));
            start.countDown();

            assertThat(java.util.List.of(first.get(), second.get()))
                    .containsExactlyInAnyOrder(true, false);
            assertThat(jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM email_verifications WHERE status = 'VERIFIED'",
                            Long.class))
                    .isEqualTo(1L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void verificationResendIsRateLimitedPerUserAndWindow() {
        String email = "rate-" + UUID.randomUUID() + "@example.com";
        identityService.signup(email, "correct horse battery");
        identityService.resendVerification(email);
        identityService.resendVerification(email);

        assertThatThrownBy(() -> identityService.resendVerification(email))
                .isInstanceOf(VerificationRateLimitedException.class);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM email_verifications", Long.class))
                .isEqualTo(3L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM email_verifications WHERE status = 'PENDING'",
                        Long.class))
                .isEqualTo(1L);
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
    void concurrentRelaysCannotClaimTheSameOutboxRow() throws Exception {
        outboxRepository.append(event(91L, 1L), NOW);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<java.util.List<OutboxMessage>> first = executor.submit(() -> {
                start.await();
                return outboxRepository.claimAvailable(
                        NOW, 1, "relay-concurrent-1", Duration.ofSeconds(30));
            });
            Future<java.util.List<OutboxMessage>> second = executor.submit(() -> {
                start.await();
                return outboxRepository.claimAvailable(
                        NOW, 1, "relay-concurrent-2", Duration.ofSeconds(30));
            });
            start.countDown();

            assertThat(java.util.stream.Stream.concat(
                            first.get().stream(), second.get().stream()))
                    .hasSize(1);
        } finally {
            executor.shutdownNow();
        }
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
                (companyId, recentSince) ->
                        com.jobradar.scheduling.CrawlPrioritySignals.empty(),
                java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC),
                Duration.ofSeconds(30),
                Duration.ofDays(14));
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

    @Test
    void releasesRetryableCollectionSoTheSameEventCanBeAttemptedAgain() {
        JobSource source = persistedSource("collection-retry");
        CrawlRun run = crawlRequestService.requestNow(source.id(), "admin", UUID.randomUUID());

        assertThat(crawlRunRepository.tryStartCollection(
                        run.id(), NOW, NOW.minus(Duration.ofMinutes(10))))
                .isTrue();
        assertThat(crawlRunRepository.releaseCollectionForRetry(run.id(), NOW.plusSeconds(1)))
                .isTrue();
        assertThat(crawlRunRepository.findById(run.id()))
                .get()
                .extracting(CrawlRun::status)
                .isEqualTo(CrawlRunStatus.REQUESTED);
        assertThat(crawlRunRepository.tryStartCollection(
                        run.id(), NOW.plusSeconds(2), NOW.minus(Duration.ofMinutes(10))))
                .isTrue();
    }

    @Test
    void processesStagingIntoCanonicalPostingsAndIgnoresDuplicateCompletedEvent() {
        JobSource source = persistedSource("processor-create");
        CrawlRun run = collectedRun(
                source,
                CrawlResult.FULL_SUCCESS,
                java.util.List.of(posting("external:one", "one"), posting("external:two", "two")));
        UUID completedEventId = UUID.randomUUID();

        ProcessingIntakeOutcome first =
                processingService.process(run.id(), completedEventId, "processor-1");
        ProcessingIntakeOutcome duplicate =
                processingService.process(run.id(), completedEventId, "processor-1");

        assertThat(first).isEqualTo(ProcessingIntakeOutcome.READY);
        assertThat(duplicate).isEqualTo(ProcessingIntakeOutcome.ALREADY_HANDLED);
        assertThat(postingRepository.findAll())
                .hasSize(2)
                .allSatisfy(posting -> {
                    assertThat(posting.status()).isEqualTo(JobPostingStatus.OPEN);
                    assertThat(posting.postingVersion()).isEqualTo(1L);
                });
        assertThat(postingSourceRepository.findAll())
                .hasSize(2)
                .allSatisfy(postingSource -> assertThat(postingSource.status())
                        .isEqualTo(JobPostingSourceStatus.ACTIVE));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM crawl_observations WHERE crawl_run_id = ?",
                        Long.class,
                        run.id()))
                .isEqualTo(2L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM job_posting_snapshots", Long.class))
                .isEqualTo(2L);
        assertThat(crawlRunRepository.findById(run.id()))
                .get()
                .extracting(CrawlRun::status)
                .isEqualTo(CrawlRunStatus.PROCESSED);
        assertThat(jobSourceRepository.findById(source.id()))
                .get()
                .extracting(JobSource::lastAppliedGeneration)
                .isEqualTo(1L);
    }

    @Test
    void updatesPostingOnceWhenAnewGenerationChangesContent() {
        JobSource source = persistedSource("processor-update");
        CrawlRun first = collectedRun(
                source,
                CrawlResult.FULL_SUCCESS,
                java.util.List.of(posting("external:one", "one")));
        processingService.process(first.id(), UUID.randomUUID(), "processor-1");
        JobSource afterFirst = jobSourceRepository.findById(source.id()).orElseThrow();

        CollectedPosting changed = new CollectedPosting(
                "external:one",
                "one",
                "https://example.com/jobs/one",
                "https://example.com/apply/one",
                "Backend Engineer one",
                "Build substantially changed systems",
                "Remote",
                "5+ years",
                "FULL_TIME",
                NOW.minus(Duration.ofDays(1)),
                NOW.plus(Duration.ofDays(60)),
                Map.of("source", "integration-test"));
        CrawlRun second = collectedRun(
                afterFirst, CrawlResult.FULL_SUCCESS, java.util.List.of(changed));

        processingService.process(second.id(), UUID.randomUUID(), "processor-1");

        assertThat(postingRepository.findAll())
                .singleElement()
                .satisfies(posting -> {
                    assertThat(posting.postingVersion()).isEqualTo(2L);
                    assertThat(posting.description()).contains("substantially changed");
                    assertThat(posting.careerMin()).isEqualTo(5);
                });
        assertThat(postingSourceRepository.findAll())
                .singleElement()
                .extracting(JobPostingSource::lastSeenGeneration)
                .isEqualTo(2L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM outbox_events WHERE event_type = 'posting.updated.v1'",
                        Long.class))
                .isEqualTo(1L);
    }

    @Test
    void partialCollectionDoesNotAdvanceMissingAndFullCollectionsCloseThenReopen() {
        JobSource source = persistedSource("processor-missing");
        CrawlRun initial = collectedRun(
                source,
                CrawlResult.FULL_SUCCESS,
                java.util.List.of(posting("external:one", "one")));
        processingService.process(initial.id(), UUID.randomUUID(), "processor-1");

        processEmptyGeneration(source.id(), CrawlResult.PARTIAL_SUCCESS);
        assertPostingState(JobPostingSourceStatus.ACTIVE, JobPostingStatus.OPEN, 1L);

        processEmptyGeneration(source.id(), CrawlResult.FULL_SUCCESS);
        assertPostingState(JobPostingSourceStatus.MISSING_1, JobPostingStatus.OPEN, 1L);
        processEmptyGeneration(source.id(), CrawlResult.FULL_SUCCESS);
        assertPostingState(JobPostingSourceStatus.MISSING_2, JobPostingStatus.OPEN, 1L);
        processEmptyGeneration(source.id(), CrawlResult.FULL_SUCCESS);
        assertPostingState(JobPostingSourceStatus.CLOSED, JobPostingStatus.CLOSED, 2L);

        JobSource beforeReopen = jobSourceRepository.findById(source.id()).orElseThrow();
        CrawlRun reopened = collectedRun(
                beforeReopen,
                CrawlResult.FULL_SUCCESS,
                java.util.List.of(posting("external:one", "one")));
        processingService.process(reopened.id(), UUID.randomUUID(), "processor-1");

        assertPostingState(JobPostingSourceStatus.ACTIVE, JobPostingStatus.OPEN, 3L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM outbox_events WHERE event_type = 'posting.closed.v1'",
                        Long.class))
                .isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM outbox_events WHERE event_type = 'posting.reopened.v1'",
                        Long.class))
                .isEqualTo(1L);
    }

    @Test
    void marksLowerGenerationStaleAfterHigherGenerationWasApplied() {
        JobSource source = persistedSource("processor-order");
        CrawlRun lower = collectedRun(
                source,
                CrawlResult.FULL_SUCCESS,
                java.util.List.of(posting("external:lower", "lower")));
        JobSource afterLowerScheduled = jobSourceRepository.findById(source.id()).orElseThrow();
        CrawlRun higher = collectedRun(
                afterLowerScheduled,
                CrawlResult.FULL_SUCCESS,
                java.util.List.of(posting("external:higher", "higher")));

        processingService.process(higher.id(), UUID.randomUUID(), "processor-1");
        ProcessingIntakeOutcome stale =
                processingService.process(lower.id(), UUID.randomUUID(), "processor-1");

        assertThat(stale).isEqualTo(ProcessingIntakeOutcome.STALE);
        assertThat(crawlRunRepository.findById(lower.id()))
                .get()
                .extracting(CrawlRun::status)
                .isEqualTo(CrawlRunStatus.STALE);
        assertThat(postingRepository.findAll())
                .singleElement()
                .extracting(JobPosting::title)
                .asString()
                .contains("higher");
    }

    private void processEmptyGeneration(long sourceId, CrawlResult result) {
        JobSource source = jobSourceRepository.findById(sourceId).orElseThrow();
        CrawlRun run = collectedRun(source, result, java.util.List.of());
        processingService.process(run.id(), UUID.randomUUID(), "processor-1");
    }

    private void assertPostingState(
            JobPostingSourceStatus sourceStatus,
            JobPostingStatus postingStatus,
            long postingVersion) {
        assertThat(postingSourceRepository.findAll())
                .singleElement()
                .extracting(JobPostingSource::status)
                .isEqualTo(sourceStatus);
        assertThat(postingRepository.findAll())
                .singleElement()
                .satisfies(posting -> {
                    assertThat(posting.status()).isEqualTo(postingStatus);
                    assertThat(posting.postingVersion()).isEqualTo(postingVersion);
                });
    }

    private EventEnvelope latestVerificationEvent() {
        UUID eventId = jdbcTemplate.queryForObject(
                """
                SELECT event_id
                FROM outbox_events
                WHERE event_type = 'email.verification.requested.v1'
                ORDER BY id DESC
                LIMIT 1
                """,
                (resultSet, rowNumber) -> UUID.fromString(resultSet.getString(1)));
        return outboxRepository.findByEventId(eventId).orElseThrow().event();
    }

    private SecretValue latestVerificationToken() {
        Object encrypted = latestVerificationEvent().payload().get("encryptedToken");
        return secretCipher.decrypt(encrypted.toString());
    }

    private boolean verifyAfter(CountDownLatch start, String token) throws InterruptedException {
        start.await();
        try {
            identityService.verifyEmail(token);
            return true;
        } catch (InvalidVerificationTokenException exception) {
            return false;
        }
    }

    private CrawlRun collectedRun(
            JobSource source, CrawlResult result, java.util.List<CollectedPosting> postings) {
        CrawlRun run = crawlRequestService.requestNow(source.id(), "admin", UUID.randomUUID());
        assertThat(crawlRunRepository.tryStartCollection(
                        run.id(), NOW, NOW.minus(Duration.ofMinutes(10))))
                .isTrue();
        assertThat(collectionFinalizationService.complete(
                        run.id(),
                        UUID.randomUUID(),
                        new CollectionResult(result, postings, "fixture:test"),
                        NOW))
                .isEqualTo(CollectorOutcome.COMPLETED);
        return crawlRunRepository.findById(run.id()).orElseThrow();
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

    private static EventEnvelope postingEvent(
            String eventType, JobPosting posting, UUID eventId) {
        return new EventEnvelope(
                eventId,
                eventType,
                1,
                NOW,
                UUID.randomUUID(),
                "JobPosting",
                posting.id(),
                posting.postingVersion(),
                Map.of(
                        "postingId", posting.id(),
                        "companyId", posting.companyId(),
                        "postingVersion", posting.postingVersion(),
                        "status", eventType.contains("closed") ? "CLOSED" : "OPEN"));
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
