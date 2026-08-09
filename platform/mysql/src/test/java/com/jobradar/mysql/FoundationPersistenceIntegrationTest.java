package com.jobradar.mysql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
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
    JdbcTemplate jdbcTemplate;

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
}
