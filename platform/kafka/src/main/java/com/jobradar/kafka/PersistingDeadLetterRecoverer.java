package com.jobradar.kafka;

import com.jobradar.deadletter.DeadLetterEvent;
import com.jobradar.deadletter.DeadLetterRepository;
import com.jobradar.deadletter.DeadLetterStatus;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.support.KafkaUtils;
import org.springframework.stereotype.Component;

@Component
public class PersistingDeadLetterRecoverer implements ConsumerRecordRecoverer {

    private final DeadLetterRepository deadLetters;
    private final EventEnvelopeJsonCodec codec;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;
    private final Duration timeout;
    private final int maxAttempts;

    public PersistingDeadLetterRecoverer(
            DeadLetterRepository deadLetters,
            EventEnvelopeJsonCodec codec,
            KafkaTemplate<String, String> kafkaTemplate,
            Clock clock,
            @Value("${jobradar.kafka.publish-timeout:PT10S}") Duration timeout,
            @Value("${jobradar.kafka.retry.max-retries:3}") int maxRetries) {
        this.deadLetters = deadLetters;
        this.codec = codec;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
        this.timeout = timeout;
        this.maxAttempts = maxRetries + 1;
    }

    @Override
    public void accept(ConsumerRecord<?, ?> record, Exception exception) {
        String payload = record.value() == null ? "" : record.value().toString();
        Throwable cause = rootCause(exception);
        DeadLetterEvent deadLetter = new DeadLetterEvent(
                null,
                record.topic(),
                record.partition(),
                record.offset(),
                consumerGroup(),
                eventId(payload),
                record.key() == null ? null : record.key().toString(),
                payload,
                cause.getClass().getName(),
                safeMessage(cause.getMessage()),
                maxAttempts,
                DeadLetterStatus.PENDING,
                null,
                clock.instant(),
                null,
                0);
        deadLetters.recordIfAbsent(deadLetter);
        publishDlt(record.topic() + ".DLT", deadLetter.messageKey(), payload);
    }

    private void publishDlt(String topic, String key, String payload) {
        try {
            kafkaTemplate
                    .send(topic, key, payload)
                    .get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Kafka DLT publish was interrupted", exception);
        } catch (Exception exception) {
            throw new IllegalStateException("Kafka did not acknowledge DLT message", exception);
        }
    }

    private UUID eventId(String payload) {
        try {
            return codec.decode(payload).eventId();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String consumerGroup() {
        String group = KafkaUtils.getConsumerGroupId();
        return group == null || group.isBlank() ? "unknown" : group;
    }

    private static Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    private static String safeMessage(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String flattened = value.replaceAll("[\\r\\n\\t]+", " ");
        return flattened.length() <= 1000 ? flattened : flattened.substring(0, 1000);
    }
}
