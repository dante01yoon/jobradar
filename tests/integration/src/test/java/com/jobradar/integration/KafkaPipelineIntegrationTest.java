package com.jobradar.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.company.Company;
import com.jobradar.company.CompanyRepository;
import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.company.SourceType;
import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.EventPublisher;
import com.jobradar.outbox.OutboxMessage;
import com.jobradar.outbox.OutboxRelayService;
import com.jobradar.outbox.OutboxRepository;
import com.jobradar.posting.JobPostingRepository;
import com.jobradar.posting.JobPostingSourceRepository;
import com.jobradar.scheduling.CrawlRequestService;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import com.jobradar.scheduling.CrawlRunStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mysql.MySQLContainer;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        classes = KafkaPipelineIntegrationTest.TestApplication.class,
        properties = {
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "spring.flyway.enabled=true",
            "spring.kafka.consumer.auto-offset-reset=earliest",
            "spring.kafka.consumer.enable-auto-commit=false",
            "spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
            "spring.kafka.consumer.value-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
            "spring.kafka.producer.acks=all",
            "spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
            "spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer",
            "spring.kafka.listener.ack-mode=record",
            "jobradar.kafka.consumer.collector.enabled=true",
            "jobradar.kafka.consumer.processor.enabled=true"
        })
class KafkaPipelineIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4.10")
            .withDatabaseName("jobradar")
            .withUsername("jobradar")
            .withPassword("jobradar-test");

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka-native:4.3.1");

    @DynamicPropertySource
    static void infrastructureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    @Autowired
    CompanyRepository companyRepository;

    @Autowired
    JobSourceRepository jobSourceRepository;

    @Autowired
    CrawlRequestService crawlRequestService;

    @Autowired
    CrawlRunRepository crawlRunRepository;

    @Autowired
    JobPostingRepository postingRepository;

    @Autowired
    JobPostingSourceRepository postingSourceRepository;

    @Autowired
    OutboxRepository outboxRepository;

    @Autowired
    OutboxRelayService relayService;

    @Autowired
    EventPublisher eventPublisher;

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
    void duplicateKafkaDeliveryStillProducesOneCollectedAndProcessedResult() {
        Company company = companyRepository.save(Company.create("Pipeline Company", NOW));
        JobSource source = jobSourceRepository.save(JobSource.create(
                company.id(),
                SourceType.FIXTURE,
                "pipeline-fixture",
                Map.of("fixture", "fixtures/openai-jobs.json"),
                Duration.ofHours(1),
                NOW));
        CrawlRun run = crawlRequestService.requestNow(
                source.id(), "integration-test", UUID.randomUUID());
        EventEnvelope requested = eventFor(run.id(), "crawl.requested.v1");

        assertThat(relayService.relayAvailable("relay-1").published()).isEqualTo(1);
        eventPublisher.publish(requested);

        await("collector completion", () -> countEvents("crawl.completed.v1") == 1L);
        EventEnvelope completed = eventFor(run.id(), "crawl.completed.v1");
        assertThat(relayService.relayAvailable("relay-1").published()).isEqualTo(1);
        eventPublisher.publish(completed);

        await(
                "processor completion",
                () -> crawlRunRepository
                        .findById(run.id())
                        .map(CrawlRun::status)
                        .filter(CrawlRunStatus.PROCESSED::equals)
                        .isPresent());

        assertThat(postingRepository.findAll()).hasSize(2);
        assertThat(postingSourceRepository.findAll()).hasSize(2);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM collected_posting_staging WHERE crawl_run_id = ?",
                        Long.class,
                        run.id()))
                .isEqualTo(2L);
        assertThat(countEvents("crawl.completed.v1")).isEqualTo(1L);
        assertThat(countEvents("posting.created.v1")).isEqualTo(2L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM processed_events WHERE consumer_name = 'collector-worker'",
                        Long.class))
                .isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM processed_events WHERE consumer_name = 'processing-worker'",
                        Long.class))
                .isEqualTo(1L);
    }

    private EventEnvelope eventFor(long aggregateId, String eventType) {
        UUID eventId = jdbcTemplate.queryForObject(
                "SELECT event_id FROM outbox_events WHERE aggregate_id = ? AND event_type = ?",
                (resultSet, rowNumber) -> UUID.fromString(resultSet.getString(1)),
                aggregateId,
                eventType);
        return outboxRepository
                .findByEventId(eventId)
                .map(OutboxMessage::event)
                .orElseThrow();
    }

    private long countEvents(String eventType) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE event_type = ?", Long.class, eventType);
        return count == null ? 0 : count;
    }

    private static void await(String description, BooleanSupplier condition) {
        Instant deadline = Instant.now().plusSeconds(15);
        while (Instant.now().isBefore(deadline)) {
            if (condition.getAsBoolean()) {
                return;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Interrupted while waiting for " + description, exception);
            }
        }
        throw new AssertionError("Timed out waiting for " + description);
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackages = "com.jobradar.mysql")
    @EnableJpaRepositories(basePackages = "com.jobradar.mysql")
    @ComponentScan(
            basePackages = {
                "com.jobradar.mysql",
                "com.jobradar.scheduling",
                "com.jobradar.collection",
                "com.jobradar.posting",
                "com.jobradar.fixture",
                "com.jobradar.kafka"
            })
    static class TestApplication {

        @Bean
        Clock testClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
