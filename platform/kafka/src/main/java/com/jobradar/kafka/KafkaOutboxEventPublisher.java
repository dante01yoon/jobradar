package com.jobradar.kafka;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.EventPublisher;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KafkaOutboxEventPublisher implements EventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final EventEnvelopeJsonCodec codec;
    private final Duration acknowledgementTimeout;

    public KafkaOutboxEventPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            EventEnvelopeJsonCodec codec,
            @Value("${jobradar.kafka.publish-timeout:PT10S}") Duration acknowledgementTimeout) {
        this.kafkaTemplate = kafkaTemplate;
        this.codec = codec;
        this.acknowledgementTimeout = acknowledgementTimeout;
    }

    @Override
    public void publish(EventEnvelope event) {
        try {
            kafkaTemplate
                    .send(event.eventType(), partitionKey(event), codec.encode(event))
                    .get(acknowledgementTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new EventPublishException("Kafka publish was interrupted", exception);
        } catch (Exception exception) {
            throw new EventPublishException("Kafka did not acknowledge the event", exception);
        }
    }

    static String partitionKey(EventEnvelope event) {
        if (event.eventType().startsWith("crawl.")) {
            Object jobSourceId = event.payload().get("jobSourceId");
            if (jobSourceId != null) {
                return jobSourceId.toString();
            }
        }
        return Long.toString(event.aggregateId());
    }

    public static final class EventPublishException extends RuntimeException {
        public EventPublishException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
