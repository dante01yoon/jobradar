package com.jobradar.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxMessage;
import com.jobradar.outbox.OutboxRelayService;
import com.jobradar.outbox.OutboxRepository;
import com.jobradar.outbox.OutboxStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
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
        classes = OutboxKafkaIntegrationTest.TestApplication.class,
        properties = {
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "spring.flyway.enabled=true",
            "spring.kafka.producer.acks=all",
            "spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
            "spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer"
        })
class OutboxKafkaIntegrationTest {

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
    OutboxRepository outboxRepository;

    @Autowired
    OutboxRelayService relayService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM outbox_events");
    }

    @Test
    void publishesClaimedOutboxEventWithStableKeyAndMarksItPublishedAfterAck() {
        EventEnvelope event = new EventEnvelope(
                UUID.randomUUID(),
                "crawl.requested.v1",
                1,
                NOW,
                UUID.randomUUID(),
                "CrawlRun",
                42L,
                1L,
                Map.of("crawlRunId", 42L, "jobSourceId", 7L, "crawlGeneration", 1L));
        OutboxMessage pending = outboxRepository.append(event, NOW);

        try (KafkaConsumer<String, String> consumer = consumer()) {
            consumer.subscribe(List.of(event.eventType()));
            consumer.poll(Duration.ofMillis(100));

            assertThat(relayService.relayAvailable("relay-integration").published()).isEqualTo(1);
            ConsumerRecord<String, String> record = awaitRecord(consumer, event.eventType());

            assertThat(record.key()).isEqualTo("7");
            assertThat(record.value()).contains(event.eventId().toString());
            assertThat(outboxRepository.findByEventId(event.eventId()))
                    .get()
                    .satisfies(published -> {
                        assertThat(published.id()).isEqualTo(pending.id());
                        assertThat(published.status()).isEqualTo(OutboxStatus.PUBLISHED);
                        assertThat(published.publishedAt()).isEqualTo(NOW);
                    });
        }
    }

    private static KafkaConsumer<String, String> consumer() {
        Map<String, Object> properties = new java.util.HashMap<>();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "relay-test-" + UUID.randomUUID());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        return new KafkaConsumer<>(properties);
    }

    private static ConsumerRecord<String, String> awaitRecord(
            KafkaConsumer<String, String> consumer, String topic) {
        Instant deadline = Instant.now().plusSeconds(10);
        while (Instant.now().isBefore(deadline)) {
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(250));
            for (ConsumerRecord<String, String> record : records) {
                if (topic.equals(record.topic())) {
                    return record;
                }
            }
        }
        throw new AssertionError("Kafka record was not received from " + topic);
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackages = "com.jobradar.mysql")
    @EnableJpaRepositories(basePackages = "com.jobradar.mysql")
    @ComponentScan(basePackages = {"com.jobradar.mysql", "com.jobradar.kafka"})
    static class TestApplication {

        @Bean
        Clock testClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
