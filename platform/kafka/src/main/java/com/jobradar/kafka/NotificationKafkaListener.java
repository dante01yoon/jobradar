package com.jobradar.kafka;

import com.jobradar.notification.NotificationPlannerService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "jobradar.kafka.consumer.notification.enabled",
        havingValue = "true")
public class NotificationKafkaListener {

    private final EventEnvelopeJsonCodec codec;
    private final NotificationPlannerService planner;

    public NotificationKafkaListener(
            EventEnvelopeJsonCodec codec, NotificationPlannerService planner) {
        this.codec = codec;
        this.planner = planner;
    }

    @KafkaListener(
            topics = {
                "${jobradar.kafka.topics.posting-created:posting.created.v1}",
                "${jobradar.kafka.topics.posting-closed:posting.closed.v1}",
                "${jobradar.kafka.topics.posting-reopened:posting.reopened.v1}"
            },
            groupId = "${jobradar.kafka.consumer.notification.group-id:jobradar-notification}")
    public void consume(String value) {
        planner.plan(codec.decode(value));
    }
}
