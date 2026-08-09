package com.jobradar.kafka;

import com.jobradar.collection.CollectorService;
import com.jobradar.outbox.EventEnvelope;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "jobradar.kafka.consumer.collector.enabled",
        havingValue = "true")
public class CollectorKafkaListener {

    private final EventEnvelopeJsonCodec codec;
    private final CollectorService collectorService;

    public CollectorKafkaListener(
            EventEnvelopeJsonCodec codec, CollectorService collectorService) {
        this.codec = codec;
        this.collectorService = collectorService;
    }

    @KafkaListener(
            topics = "${jobradar.kafka.topics.crawl-requested:crawl.requested.v1}",
            groupId = "${jobradar.kafka.consumer.collector.group-id:jobradar-collector}")
    public void consume(String value) {
        EventEnvelope event = codec.decode(value);
        requireType(event, "crawl.requested.v1");
        collectorService.collect(payloadLong(event, "crawlRunId"), event.eventId());
    }

    private static void requireType(EventEnvelope event, String expected) {
        if (!expected.equals(event.eventType())) {
            throw new IllegalArgumentException("Expected " + expected + " but got " + event.eventType());
        }
    }

    static long payloadLong(EventEnvelope event, String key) {
        Object value = event.payload().get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text) {
            return Long.parseLong(text);
        }
        throw new IllegalArgumentException("Event payload is missing " + key);
    }
}
