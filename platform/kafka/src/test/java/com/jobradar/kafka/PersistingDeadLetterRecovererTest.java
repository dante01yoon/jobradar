package com.jobradar.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobradar.deadletter.DeadLetterEvent;
import com.jobradar.deadletter.DeadLetterRepository;
import com.jobradar.outbox.EventEnvelope;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

class PersistingDeadLetterRecovererTest {

    @Test
    void persistsFailureMetadataAndPublishesOriginalPayloadToDlt() {
        String payload = "{\"eventId\":\"test\"}";
        UUID eventId = UUID.randomUUID();
        EventEnvelopeJsonCodec codec = mock(EventEnvelopeJsonCodec.class);
        when(codec.decode(payload)).thenReturn(new EventEnvelope(
                eventId,
                "posting.created.v1",
                1,
                Instant.parse("2026-08-09T12:00:00Z"),
                UUID.randomUUID(),
                "JobPosting",
                42,
                1,
                Map.of("postingId", 42)));
        AtomicReference<DeadLetterEvent> saved = new AtomicReference<>();
        DeadLetterRepository repository = capturingRepository(saved);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(kafka.send("posting.created.v1.DLT", "42", payload))
                .thenReturn(CompletableFuture.completedFuture(null));
        PersistingDeadLetterRecoverer recoverer = new PersistingDeadLetterRecoverer(
                repository,
                codec,
                kafka,
                Clock.fixed(Instant.parse("2026-08-09T12:05:00Z"), ZoneOffset.UTC),
                Duration.ofSeconds(1),
                3);

        recoverer.accept(
                new ConsumerRecord<>("posting.created.v1", 2, 19L, "42", payload),
                new RuntimeException("listener failed"));

        assertThat(saved.get()).satisfies(deadLetter -> {
            assertThat(deadLetter.eventId()).isEqualTo(eventId);
            assertThat(deadLetter.originalPartition()).isEqualTo(2);
            assertThat(deadLetter.originalOffset()).isEqualTo(19);
            assertThat(deadLetter.retryCount()).isEqualTo(4);
            assertThat(deadLetter.failureMessage()).isEqualTo("listener failed");
        });
        verify(kafka).send("posting.created.v1.DLT", "42", payload);
    }

    private static DeadLetterRepository capturingRepository(
            AtomicReference<DeadLetterEvent> saved) {
        return new DeadLetterRepository() {
            @Override
            public DeadLetterEvent recordIfAbsent(DeadLetterEvent event) {
                saved.set(event);
                return event;
            }

            @Override
            public List<DeadLetterEvent> findAll(int limit) {
                return List.of();
            }

            @Override
            public Optional<DeadLetterEvent> claimForReplay(
                    long id, Instant now, Duration leaseDuration) {
                return Optional.empty();
            }

            @Override
            public void markReplayed(long id, Instant replayedAt) {}

            @Override
            public void releaseReplay(long id) {}
        };
    }
}
