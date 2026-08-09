package com.jobradar.kafka;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.posting.ProcessingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "jobradar.kafka.consumer.processor.enabled",
        havingValue = "true")
public class ProcessingKafkaListener {

    private final EventEnvelopeJsonCodec codec;
    private final ProcessingService processingService;
    private final String owner;

    public ProcessingKafkaListener(
            EventEnvelopeJsonCodec codec,
            ProcessingService processingService,
            @Value("${jobradar.processor.instance-id:${HOSTNAME:local-processor}}") String owner) {
        this.codec = codec;
        this.processingService = processingService;
        this.owner = owner;
    }

    @KafkaListener(
            topics = "${jobradar.kafka.topics.crawl-completed:crawl.completed.v1}",
            groupId = "${jobradar.kafka.consumer.processor.group-id:jobradar-processor}")
    public void consume(String value) {
        EventEnvelope event = codec.decode(value);
        if (!"crawl.completed.v1".equals(event.eventType())) {
            throw new IllegalArgumentException(
                    "Expected crawl.completed.v1 but got " + event.eventType());
        }
        processingService.process(
                CollectorKafkaListener.payloadLong(event, "crawlRunId"), event.eventId(), owner);
    }
}
