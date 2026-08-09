package com.jobradar.kafka;

import com.jobradar.deadletter.DeadLetterReplayPublisher;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KafkaDeadLetterReplayPublisher implements DeadLetterReplayPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Duration timeout;

    public KafkaDeadLetterReplayPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${jobradar.kafka.publish-timeout:PT10S}") Duration timeout) {
        this.kafkaTemplate = kafkaTemplate;
        this.timeout = timeout;
    }

    @Override
    public void publish(String topic, String key, String payload) {
        try {
            kafkaTemplate
                    .send(topic, key, payload)
                    .get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new DeadLetterPublishException("Kafka replay was interrupted", exception);
        } catch (Exception exception) {
            throw new DeadLetterPublishException("Kafka did not acknowledge replay", exception);
        }
    }

    public static final class DeadLetterPublishException extends RuntimeException {
        public DeadLetterPublishException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
