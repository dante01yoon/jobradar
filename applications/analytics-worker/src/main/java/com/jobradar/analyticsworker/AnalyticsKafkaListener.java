package com.jobradar.analyticsworker;

import com.jobradar.analytics.AnalyticsProjectionService;
import com.jobradar.kafka.EventEnvelopeJsonCodec;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class AnalyticsKafkaListener {

    private final EventEnvelopeJsonCodec codec;
    private final AnalyticsProjectionService analytics;

    public AnalyticsKafkaListener(
            EventEnvelopeJsonCodec codec, AnalyticsProjectionService analytics) {
        this.codec = codec;
        this.analytics = analytics;
    }

    @KafkaListener(
            topics = {
                "${jobradar.kafka.topics.posting-created:posting.created.v1}",
                "${jobradar.kafka.topics.posting-updated:posting.updated.v1}",
                "${jobradar.kafka.topics.posting-closed:posting.closed.v1}",
                "${jobradar.kafka.topics.posting-reopened:posting.reopened.v1}"
            },
            groupId = "${jobradar.kafka.consumer.analytics.group-id:jobradar-analytics}")
    public void consume(String value) {
        analytics.project(codec.decode(value));
    }
}
